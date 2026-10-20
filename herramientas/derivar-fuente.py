#!/usr/bin/env python3
"""Deriva las tipografias de Codice a partir de Victor Mono (SIL OFL 1.1).

Uso (con fontTools instalado, por ejemplo en un venv):
    python3 herramientas/derivar-fuente.py [carpeta-origen] [carpeta-salida]

Por defecto lee herramientas/origen (las letras de Victor Mono 1.560 ya con sus formas alternativas
a un solo piso) y escribe en src/main/resources/codice/fuentes.

Familias que genera:
  Codice Mono   (Regular, Bold, Italic): trazo algo mas grueso y esquinas redondeadas; la a de un piso, el cero con
                marca, el siete tachado, el nueve con cola y casi todas las letras de caracter manuscrito.
  Codice Script (Regular, Italic): la cursiva de Victor Mono enderezada, 100% manuscrita, con esquinas suaves.
Las letras script de Codice Mono se encajan en su celda; la cursiva no (ver main), porque sus enlaces dependen
de la posicion original de cada glifo.
"""
import math
import os
import sys
from pathlib import Path

from fontTools.misc.bezierTools import splitQuadraticAtT
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont

VERSION = "2.0"
AVISO = (" Codice Mono y Codice Script son versiones modificadas de Victor Mono hechas por el proyecto Codice: "
         "esquinas redondeadas, a de un solo piso, cero con marca, siete tachado, nueve con cola y letras manuscritas.")
LETRAS_SCRIPT = ("f", "g", "y", "k", "z", "v", "w", "r", "l", "h", "j", "b", "p", "q", "x", "t")
# Cuanto se engorda el trazo, por lado y en unidades (1100 por em): 38 son ~0,9 px a 13 px.
GROSOR = 38
BASE = ""


def sub(a, b): return (a[0]-b[0], a[1]-b[1])
def add(a, b): return (a[0]+b[0], a[1]+b[1])
def mul(a, k): return (a[0]*k, a[1]*k)
def norm(a): return math.hypot(a[0], a[1])
def unit(a):
    n = norm(a)
    return (a[0]/n, a[1]/n) if n > 1e-9 else (0.0, 0.0)
def cross(a, b): return a[0]*b[1]-a[1]*b[0]


def contornos(rec):
    """RecordingPen -> lista de contornos; cada uno es una lista de segmentos ('L',p0,p1) o ('Q',p0,c,p1)."""
    res, seg, inicio, actual = [], None, None, None
    for op, args in rec.value:
        if op == 'moveTo':
            seg, inicio, actual = [], args[0], args[0]
        elif op == 'lineTo':
            seg.append(('L', actual, args[0])); actual = args[0]
        elif op == 'qCurveTo':
            pts = list(args)
            if pts[-1] is None:
                return None  # contorno sin puntos en curva: no se toca
            offs, fin = pts[:-1], pts[-1]
            for i, off in enumerate(offs):
                nxt = fin if i == len(offs)-1 else ((off[0]+offs[i+1][0])/2, (off[1]+offs[i+1][1])/2)
                seg.append(('Q', actual, off, nxt)); actual = nxt
        elif op in ('closePath', 'endPath'):
            if actual != inicio:
                seg.append(('L', actual, inicio))
            res.append(seg)
        else:
            return None
    return res


def largo(s):
    if s[0] == 'L':
        return norm(sub(s[2], s[1]))
    return (norm(sub(s[3], s[1])) + norm(sub(s[2], s[1])) + norm(sub(s[3], s[2]))) / 2


def tg_ini(s):
    if s[0] == 'L':
        return unit(sub(s[2], s[1]))
    t = unit(sub(s[2], s[1]))
    return t if t != (0.0, 0.0) else unit(sub(s[3], s[1]))


def tg_fin(s):
    if s[0] == 'L':
        return unit(sub(s[2], s[1]))
    t = unit(sub(s[3], s[2]))
    return t if t != (0.0, 0.0) else unit(sub(s[3], s[1]))


def recortar(s, a, b):
    """Parte del segmento entre las fracciones a y b (0..1)."""
    if s[0] == 'L':
        d = sub(s[2], s[1])
        return ('L', add(s[1], mul(d, a)), add(s[1], mul(d, b)))
    p0, c, p1 = s[1], s[2], s[3]
    if a > 0 and b < 1:
        partes = splitQuadraticAtT(p0, c, p1, a, b)
        q = partes[1]
    elif a > 0:
        q = splitQuadraticAtT(p0, c, p1, a)[1]
    elif b < 1:
        q = splitQuadraticAtT(p0, c, p1, b)[0]
    else:
        q = (p0, c, p1)
    return ('Q', q[0], q[1], q[2])


def engrosar(rec, d):
    """Engorda el trazo: cada punto se desplaza d unidades hacia fuera (hacia la izquierda del sentido del contorno)."""
    cs = contornos(rec)
    if cs is None or d == 0:
        return rec
    from fontTools.pens.recordingPen import RecordingPen
    pen = RecordingPen()
    for seg in cs:
        n = len(seg)
        if n < 1:
            continue
        # desplazamiento de cada ancla (inicio de seg[i] = fin de seg[i-1])
        desp = []
        for i in range(n):
            a = tg_fin(seg[i-1])
            b = tg_ini(seg[i])
            na, nb = (-a[1], a[0]), (-b[1], b[0])
            k = 1 + na[0]*nb[0] + na[1]*nb[1]
            if k < 0.35:
                k = 0.35
            v = ((na[0]+nb[0])/k, (na[1]+nb[1])/k)
            m = norm(v)
            if m > 1.8:
                v = mul(v, 1.8/m)
            desp.append(mul(v, d))
        def mv(pt, dp):
            return (pt[0]+dp[0], pt[1]+dp[1])
        pen.moveTo(mv(seg[0][1], desp[0]))
        for i, sg in enumerate(seg):
            fin = mv(sg[-1], desp[(i+1) % n])
            if sg[0] == 'L':
                pen.lineTo(fin)
            else:
                t = unit(add(tg_ini(sg), tg_fin(sg)))
                nrm = (-t[1], t[0])
                c = mv(sg[2], mul(nrm, d))
                pen.qCurveTo(c, fin)
        pen.closePath()
    return pen

def redondear(rec, radio, umbral=28.0):
    cs = contornos(rec)
    if cs is None or radio <= 0:
        return rec
    pen = TTGlyphPen(None)
    for seg in cs:
        n = len(seg)
        if n < 2:
            continue
        # radio disponible en cada unión (entre seg[i] y seg[i+1])
        rad = []
        for i in range(n):
            a, b = seg[i], seg[(i+1) % n]
            ang = math.degrees(math.acos(max(-1, min(1, tg_fin(a)[0]*tg_ini(b)[0] + tg_fin(a)[1]*tg_ini(b)[1]))))
            if ang < umbral:
                rad.append(0.0)
            else:
                rad.append(min(radio, 0.4*largo(a), 0.4*largo(b)))
        nuevos = []
        for i in range(n):
            s = seg[i]
            L = max(largo(s), 1e-6)
            ra, rb = rad[i-1], rad[i]
            fa, fb = ra/L, 1 - rb/L
            if fb <= fa:
                fa, fb = 0, 1
            nuevos.append(recortar(s, fa, fb) if (ra or rb) else s)
        salida = []
        for i in range(n):
            s = nuevos[i]
            salida.append(s)
            if rad[i] > 0:
                t = nuevos[(i+1) % n]
                A, B = s[-1], t[1]
                tA, tB = tg_fin(s), tg_ini(t)
                den = cross(tA, tB)
                P = seg[(i+1) % n][1]
                X = P
                if abs(den) > 1e-6:
                    sA = cross(sub(B, A), tB)/den
                    uB = cross(sub(B, A), tA)/den
                    if sA > 0 and uB > 0:
                        X = add(A, mul(tA, sA))
                salida.append(('Q', A, X, B))
        pen.moveTo(tuple(round(v) for v in salida[0][1]))
        for s in salida:
            if s[0] == 'L':
                pen.lineTo(tuple(round(v) for v in s[2]))
            else:
                pen.qCurveTo(tuple(round(v) for v in s[2]), tuple(round(v) for v in s[3]))
        pen.closePath()
    return pen.glyph()


def encajar(rec, avance, margen=26):
    """Centra el dibujo en su celda y lo estrecha si se sale: en una fuente mono nada puede invadir al vecino."""
    bp = BoundsPen(None)
    rec.replay(bp)
    if bp.bounds is None:
        return rec
    x0, _, x1, _ = bp.bounds
    ancho = x1 - x0
    k = min(1.0, (avance - 2*margen) / ancho) if ancho > 0 else 1.0
    desplazo = (avance - ancho*k) / 2 - x0*k
    r2 = DecomposingRecordingPen(None)
    rec.replay(TransformPen(r2, (k, 0, 0, 1, desplazo, 0)))
    return r2


def construir(origen, destino, familia, estilo, radio=0, deslinear=0.0, script_de=None, letras=(),
              encajar_todo=False, negrita=False, cursiva=False, grosor=0):
    f = TTFont(BASE / origen)
    glifos = set(f.getGlyphOrder())
    # Las acentuadas (á, à, ä...) deben usar la a de un solo piso: se cambia el componente antes de aplanar.
    if "a.ss01" in glifos:
        for n in f.getGlyphOrder():
            g = f["glyf"][n]
            if g.isComposite():
                for c in g.components:
                    if c.glyphName == "a":
                        c.glyphName = "a.ss01"
    gs = f.getGlyphSet()
    recs = {}
    for n in f.getGlyphOrder():
        r = DecomposingRecordingPen(gs)
        gs[n].draw(r)
        recs[n] = r
    if script_de:
        o = TTFont(BASE / script_de)
        ogs = o.getGlyphSet()
        t = math.tan(math.radians(-o["post"].italicAngle))
        for n in letras:
            if n in o.getGlyphOrder() and n in recs:
                r = DecomposingRecordingPen(ogs)
                ogs[n].draw(r)
                r2 = DecomposingRecordingPen(None)
                r.replay(TransformPen(r2, (1, 0, -t, 1, 0, 0)))
                recs[n] = encajar(r2, f["hmtx"][n][0])
    if deslinear:
        t = math.tan(math.radians(-f["post"].italicAngle)) * deslinear
        for n, r in recs.items():
            r2 = DecomposingRecordingPen(None)
            r.replay(TransformPen(r2, (1, 0, -t, 1, 0, 0)))
            recs[n] = r2
    if encajar_todo:
        for n in list(recs):
            recs[n] = encajar(recs[n], f["hmtx"][n][0])
    if grosor:
        for n in list(recs):
            recs[n] = engrosar(recs[n], grosor)
    cambios = {0x61: "a.ss01", 0x30: "zero.ss05", 0x37: "seven.ss06", 0x39: "nine.ss07"}
    for tabla in f["cmap"].tables:
        if tabla.isUnicode():
            for cod, gl in cambios.items():
                if gl in glifos and cod in tabla.cmap:
                    tabla.cmap[cod] = gl
    glyf, hmtx = f["glyf"], f["hmtx"]
    for n, r in recs.items():
        g = redondear(r, radio) if radio else None
        if g is None or not hasattr(g, "numberOfContours"):
            pen = TTGlyphPen(None)
            r.replay(pen)
            g = pen.glyph()
        glyf[n] = g
        g.recalcBounds(glyf)
        adv, _ = hmtx[n]
        hmtx[n] = (adv, getattr(g, "xMin", 0))
    for tabla in ("fpgm", "prep", "cvt "):
        if tabla in f:
            del f[tabla]
    if deslinear:
        f["post"].italicAngle = f["post"].italicAngle * (1 - min(1.0, deslinear))

    nombres = f["name"]
    copyright_original = nombres.getDebugName(0) or ""
    if "Codice Mono" in copyright_original:
        copyright_original = copyright_original[:copyright_original.index(" Codice Mono")]
    for ident in (16, 17, 21, 22):
        nombres.removeNames(nameID=ident)
    completo = familia if estilo == "Regular" else f"{familia} {estilo}"
    postscript = familia.replace(" ", "") + "-" + estilo
    for plat, cod, idi in ((1, 0, 0), (3, 1, 0x409)):
        nombres.setName(copyright_original + AVISO, 0, plat, cod, idi)
        nombres.setName(familia, 1, plat, cod, idi)
        nombres.setName(estilo, 2, plat, cod, idi)
        nombres.setName(f"{VERSION};CODC;{postscript}", 3, plat, cod, idi)
        nombres.setName(completo, 4, plat, cod, idi)
        nombres.setName(f"Version {VERSION}", 5, plat, cod, idi)
        nombres.setName(postscript, 6, plat, cod, idi)
        nombres.setName("Licensed under the SIL Open Font License, Version 1.1.", 13, plat, cod, idi)
        nombres.setName("https://openfontlicense.org", 14, plat, cod, idi)
    os2, cabeza = f["OS/2"], f["head"]
    os2.usWeightClass = 700 if negrita else 400
    seleccion = os2.fsSelection & ~(1 | (1 << 5) | (1 << 6))
    seleccion |= (1 if cursiva else 0) | ((1 << 5) if negrita else 0) | ((1 << 6) if not (negrita or cursiva) else 0)
    os2.fsSelection = seleccion
    cabeza.macStyle = (1 if negrita else 0) | (2 if cursiva else 0)
    f.save(destino)
    print("listo", destino, Path(destino).stat().st_size // 1024, "KB")


def main():
    global BASE
    aqui = Path(__file__).resolve().parent
    BASE = Path(sys.argv[1]) if len(sys.argv) > 1 else aqui / "origen"
    salida = Path(sys.argv[2]) if len(sys.argv) > 2 else aqui.parent / "src/main/resources/codice/fuentes"
    salida.mkdir(parents=True, exist_ok=True)
    construir("CodiceMono-Regular.ttf", salida / "CodiceMono-Regular.ttf", "Codice Mono", "Regular", radio=62,
              script_de="CodiceMono-Italic.ttf", letras=LETRAS_SCRIPT, grosor=GROSOR)
    construir("CodiceMono-Bold.ttf", salida / "CodiceMono-Bold.ttf", "Codice Mono", "Bold", radio=62, negrita=True,
              grosor=GROSOR // 2)
    # La cursiva usa unas 120 reglas contextuales para enlazar letras: sus glifos alternativos tienen posiciones
    # pensadas a mano, asi que NO se encajan en la celda (centrarlos desarma los enlaces).
    construir("CodiceMono-Italic.ttf", salida / "CodiceMono-Italic.ttf", "Codice Mono", "Italic", radio=48,
              cursiva=True, grosor=GROSOR)
    construir("CodiceMono-Italic.ttf", salida / "CodiceScript-Regular.ttf", "Codice Script", "Regular", radio=42,
              deslinear=1.0, grosor=GROSOR)
    construir("CodiceMono-Italic.ttf", salida / "CodiceScript-Italic.ttf", "Codice Script", "Italic", radio=48,
              cursiva=True, grosor=GROSOR)


if __name__ == "__main__":
    main()
