#!/usr/bin/env python3
"""Motor local de Códice. Aprende del código que guardas y de las sugerencias que eliges.

Solo usa la biblioteca estándar de Python 3.8+. No sale a la red.
Habla con Códice por stdin/stdout: una línea JSON por pedido y una por respuesta.

Pedidos:
  {"id": 1, "op": "sugerir", "lenguaje": "Python", "antes": "...", "prefijo": "pr", "opciones": ["print"]}
  {"id": 2, "op": "aprender", "lenguaje": "Python", "ruta": "/a/b.py", "texto": "..."}
  {"id": 3, "op": "elegida", "lenguaje": "Python", "antes": "...", "palabra": "print", "saltadas": ["pass"]}
  {"id": 4, "op": "estado"}
  {"id": 5, "op": "olvidar"}

Cómo aprende:
  - Cuenta qué palabra suele venir después de una o dos fichas (un modelo de n-gramas).
  - Cada archivo guardado reemplaza lo que había aportado antes, así guardar diez veces no infla nada.
  - Cada sugerencia elegida sube un refuerzo; las que saltaste para llegar a ella bajan un poco.
"""

import json
import math
import os
import re
import sys
import tempfile
import time
from collections import Counter, defaultdict

VERSION = 1
MAX_ARCHIVOS = 600
MAX_TEXTO = 400_000
GUARDAR_CADA = 4.0

FICHA = re.compile(r"[A-Za-z_$][A-Za-z0-9_$]*|[0-9]+|\S")
PALABRA = re.compile(r"^[A-Za-z_$][A-Za-z0-9_$]*$")
INICIO = "␂"


def fichas(texto):
    return FICHA.findall(texto or "")


def contexto(antes, prefijo):
    """Las dos fichas previas a la palabra que se está escribiendo."""
    previas = fichas(antes or "")
    if prefijo and previas and previas[-1] == prefijo:
        previas = previas[:-1]
    p1 = previas[-1] if len(previas) >= 1 else INICIO
    p2 = previas[-2] if len(previas) >= 2 else INICIO
    return p2, p1


def contar(texto):
    """Lo que aporta un archivo: unigramas, bigramas y trigramas que terminan en palabra."""
    aporte = Counter()
    p2, p1 = INICIO, INICIO
    for ficha in fichas(texto):
        if PALABRA.match(ficha) and len(ficha) >= 2:
            aporte["1\t" + ficha] += 1
            aporte["2\t" + p1 + "\t" + ficha] += 1
            aporte["3\t" + p2 + "\t" + p1 + "\t" + ficha] += 1
        p2, p1 = p1, ficha
    return aporte


class Lengua:
    """Lo aprendido para un lenguaje."""

    def __init__(self):
        self.archivos = {}
        self.refuerzo = Counter()
        self.uso = Counter()
        self.uni = Counter()
        self.bi = defaultdict(Counter)
        self.tri = defaultdict(Counter)

    def sumar(self, aporte, signo):
        for clave, n in aporte.items():
            partes = clave.split("\t")
            if partes[0] == "1":
                self.uni[partes[1]] += signo * n
                if self.uni[partes[1]] <= 0:
                    del self.uni[partes[1]]
            elif partes[0] == "2":
                tabla = self.bi[partes[1]]
                tabla[partes[2]] += signo * n
                if tabla[partes[2]] <= 0:
                    del tabla[partes[2]]
                if not tabla:
                    del self.bi[partes[1]]
            else:
                llave = (partes[1], partes[2])
                tabla = self.tri[llave]
                tabla[partes[3]] += signo * n
                if tabla[partes[3]] <= 0:
                    del tabla[partes[3]]
                if not tabla:
                    del self.tri[llave]

    def aprender(self, ruta, texto):
        viejo = self.archivos.pop(ruta, None)
        if viejo is not None:
            self.sumar(viejo["n"], -1)
        aporte = contar(texto)
        self.archivos[ruta] = {"t": time.time(), "n": aporte}
        self.sumar(aporte, 1)
        while len(self.archivos) > MAX_ARCHIVOS:
            antiguo = min(self.archivos, key=lambda r: self.archivos[r]["t"])
            self.sumar(self.archivos.pop(antiguo)["n"], -1)
        return sum(n for clave, n in aporte.items() if clave.startswith("1\t"))

    def puntuar(self, palabra, p2, p1):
        tri = self.tri.get((p2, p1))
        bi = self.bi.get(p1)
        total_uni = sum(self.uni.values()) or 1
        s = 0.0
        if tri:
            s += 3.0 * tri.get(palabra, 0) / (sum(tri.values()) or 1)
        if bi:
            s += 2.0 * bi.get(palabra, 0) / (sum(bi.values()) or 1)
        s += 1.0 * math.log1p(self.uni.get(palabra, 0)) / math.log1p(total_uni)
        s += 0.35 * math.tanh(self.refuerzo.get(palabra, 0) / 3.0)
        return s

    def sugerir(self, prefijo, antes, opciones, limite=8):
        p2, p1 = contexto(antes, prefijo)
        bajo = (prefijo or "").lower()
        candidatas = []
        vistas = set()
        for orden, palabra in enumerate(opciones or []):
            if palabra not in vistas:
                vistas.add(palabra)
                candidatas.append((palabra, orden))
        if bajo:
            for palabra in self.uni:
                if palabra not in vistas and palabra.lower().startswith(bajo) and palabra != prefijo:
                    vistas.add(palabra)
                    candidatas.append((palabra, None))
        puntuadas = []
        for palabra, orden in candidatas:
            s = self.puntuar(palabra, p2, p1)
            if orden is not None:
                # Lo que ya proponía Códice tiene un empujón pequeño que decrece con su posición.
                s += 0.12 / (1 + orden)
            puntuadas.append((s, palabra, orden is None))
        puntuadas.sort(key=lambda x: (-x[0], x[1]))
        return [{"palabra": p, "nueva": nueva, "puntos": round(s, 4)} for s, p, nueva in puntuadas[:limite]]

    def elegida(self, palabra, saltadas, antes):
        self.refuerzo[palabra] += 1
        for otra in saltadas or []:
            if otra != palabra:
                self.refuerzo[otra] -= 0.25
        p2, p1 = contexto(antes, None)
        aporte = Counter({
            "1\t" + palabra: 1,
            "2\t" + p1 + "\t" + palabra: 1,
            "3\t" + p2 + "\t" + p1 + "\t" + palabra: 1,
        })
        self.uso.update(aporte)
        self.sumar(aporte, 1)

    def a_json(self):
        return {
            "archivos": {r: {"t": d["t"], "n": dict(d["n"])} for r, d in self.archivos.items()},
            "refuerzo": dict(self.refuerzo),
            "uso": dict(self.uso),
        }

    @classmethod
    def de_json(cls, datos):
        lengua = cls()
        for ruta, d in (datos.get("archivos") or {}).items():
            aporte = Counter(d.get("n") or {})
            lengua.archivos[ruta] = {"t": d.get("t", 0), "n": aporte}
            lengua.sumar(aporte, 1)
        lengua.refuerzo = Counter(datos.get("refuerzo") or {})
        lengua.uso = Counter(datos.get("uso") or {})
        lengua.sumar(lengua.uso, 1)
        return lengua


class Cerebro:
    def __init__(self, ruta):
        self.ruta = ruta
        self.lenguas = {}
        self.sucio = False
        self.ultimo_guardado = 0.0
        self.cargar()

    def lengua(self, nombre):
        nombre = nombre or "Texto"
        if nombre not in self.lenguas:
            self.lenguas[nombre] = Lengua()
        return self.lenguas[nombre]

    def cargar(self):
        try:
            with open(self.ruta, "r", encoding="utf-8") as f:
                datos = json.load(f)
        except (OSError, ValueError):
            return
        if datos.get("version") != VERSION:
            return
        for nombre, d in (datos.get("lenguas") or {}).items():
            self.lenguas[nombre] = Lengua.de_json(d)

    def guardar(self, forzar=False):
        if not self.sucio:
            return
        if not forzar and time.time() - self.ultimo_guardado < GUARDAR_CADA:
            return
        carpeta = os.path.dirname(self.ruta)
        os.makedirs(carpeta, exist_ok=True)
        datos = {"version": VERSION, "lenguas": {n: l.a_json() for n, l in self.lenguas.items()}}
        fd, temporal = tempfile.mkstemp(dir=carpeta, prefix=".cerebro-", suffix=".json")
        try:
            with os.fdopen(fd, "w", encoding="utf-8") as f:
                json.dump(datos, f, ensure_ascii=False, separators=(",", ":"))
            os.replace(temporal, self.ruta)
        except OSError:
            try:
                os.unlink(temporal)
            except OSError:
                pass
            return
        self.sucio = False
        self.ultimo_guardado = time.time()

    def estado(self):
        lenguas = {}
        for nombre, l in sorted(self.lenguas.items()):
            lenguas[nombre] = {
                "archivos": len(l.archivos),
                "palabras": len(l.uni),
                "elegidas": int(sum(v for v in l.refuerzo.values() if v > 0)),
            }
        return {"lenguas": lenguas, "ruta": self.ruta}

    def atender(self, pedido):
        op = pedido.get("op")
        if op == "sugerir":
            lengua = self.lenguas.get(pedido.get("lenguaje") or "Texto") or Lengua()
            return {"palabras": lengua.sugerir(pedido.get("prefijo", ""), pedido.get("antes", ""),
                                               pedido.get("opciones") or [])}
        if op == "aprender":
            texto = pedido.get("texto") or ""
            ruta = pedido.get("ruta") or ""
            if not ruta or len(texto) > MAX_TEXTO:
                return {"aprendidas": 0}
            n = self.lengua(pedido.get("lenguaje")).aprender(ruta, texto)
            self.sucio = True
            self.guardar()
            return {"aprendidas": n}
        if op == "elegida":
            palabra = pedido.get("palabra") or ""
            if PALABRA.match(palabra):
                self.lengua(pedido.get("lenguaje")).elegida(palabra, pedido.get("saltadas"), pedido.get("antes", ""))
                self.sucio = True
                self.guardar()
            return {"ok": True}
        if op == "estado":
            return self.estado()
        if op == "olvidar":
            self.lenguas = {}
            self.sucio = True
            self.guardar(forzar=True)
            return {"ok": True}
        if op == "guardar":
            self.guardar(forzar=True)
            return {"ok": True}
        return {"error": "No conozco la operación " + str(op) + "."}


def ruta_por_defecto():
    return os.path.join(os.path.expanduser("~"), ".codice", "ia", "cerebro.json")


def main():
    ruta = sys.argv[1] if len(sys.argv) > 1 else ruta_por_defecto()
    cerebro = Cerebro(ruta)
    print(json.dumps({"id": 0, "listo": True, "version": VERSION}), flush=True)
    try:
        for linea in sys.stdin:
            linea = linea.strip()
            if not linea:
                continue
            ident = None
            try:
                pedido = json.loads(linea)
                ident = pedido.get("id")
                respuesta = cerebro.atender(pedido)
            except Exception as error:  # Un pedido roto no debe tumbar el motor.
                respuesta = {"error": str(error)}
            respuesta["id"] = ident
            print(json.dumps(respuesta, ensure_ascii=False), flush=True)
    finally:
        cerebro.guardar(forzar=True)


if __name__ == "__main__":
    main()
