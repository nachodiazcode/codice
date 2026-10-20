package codice.desafios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import codice.desafios.Desafio.Lenguaje;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DesafiosTest {
    private static final Duration LIMITE = Duration.ofSeconds(8);

    /** Una solución correcta de cada desafío: si alguna falla, el error está en los casos del catálogo. */
    private static final Map<String, String> PYTHON = Map.ofEntries(
            Map.entry("suma-pares", "def suma_pares(numeros):\n    return sum(n for n in numeros if n % 2 == 0)\n"),
            Map.entry("invertir", "def invertir(texto):\n    return texto[::-1]\n"),
            Map.entry("fizzbuzz", "def fizzbuzz(n):\n    r = []\n    for i in range(1, n + 1):\n"
                    + "        r.append('FizzBuzz' if i % 15 == 0 else 'Fizz' if i % 3 == 0 else 'Buzz' if i % 5 == 0 else str(i))\n    return r\n"),
            Map.entry("maximo", "def maximo(numeros):\n    m = numeros[0]\n    for n in numeros:\n        if n > m:\n            m = n\n    return m\n"),
            Map.entry("palindromo", "def es_palindromo(texto):\n    t = texto.replace(' ', '').lower()\n    return t == t[::-1]\n"),
            Map.entry("anagramas", "def son_anagramas(a, b):\n    return sorted(a.lower()) == sorted(b.lower())\n"),
            Map.entry("busqueda-binaria", "def buscar(lista, objetivo):\n    i, f = 0, len(lista) - 1\n    while i <= f:\n"
                    + "        m = (i + f) // 2\n        if lista[m] == objetivo:\n            return m\n        if lista[m] < objetivo:\n"
                    + "            i = m + 1\n        else:\n            f = m - 1\n    return -1\n"),
            Map.entry("frecuencias", "def frecuencias(texto):\n    d = {}\n    for p in texto.lower().split():\n        d[p] = d.get(p, 0) + 1\n    return d\n"),
            Map.entry("dos-sumas", "def dos_sumas(numeros, objetivo):\n    vistos = {}\n    for i, n in enumerate(numeros):\n"
                    + "        if objetivo - n in vistos:\n            return [vistos[objetivo - n], i]\n        vistos[n] = i\n"),
            Map.entry("parentesis", "def equilibrados(texto):\n    pila = []\n    par = {')': '(', ']': '[', '}': '{'}\n    for ch in texto:\n"
                    + "        if ch in '([{':\n            pila.append(ch)\n        elif ch in par:\n"
                    + "            if not pila or pila.pop() != par[ch]:\n                return False\n    return not pila\n"),
            Map.entry("islas", "def contar_islas(mapa):\n    vistos = set()\n    def hundir(f, c):\n"
                    + "        if f < 0 or c < 0 or f >= len(mapa) or c >= len(mapa[0]) or (f, c) in vistos or mapa[f][c] != '1':\n            return\n"
                    + "        vistos.add((f, c))\n        for df, dc in ((1,0),(-1,0),(0,1),(0,-1)):\n            hundir(f + df, c + dc)\n"
                    + "    n = 0\n    for f in range(len(mapa)):\n        for c in range(len(mapa[0])):\n"
                    + "            if mapa[f][c] == '1' and (f, c) not in vistos:\n                n += 1\n                hundir(f, c)\n    return n\n"),
            Map.entry("camino-corto", "import heapq\ndef camino_mas_corto(aristas, inicio, fin):\n    g = {}\n    for a, b, p in aristas:\n"
                    + "        g.setdefault(a, []).append((b, p))\n        g.setdefault(b, []).append((a, p))\n    dist = {inicio: 0}\n    cola = [(0, inicio)]\n"
                    + "    while cola:\n        d, n = heapq.heappop(cola)\n        if n == fin:\n            return d\n        if d > dist.get(n, 1e18):\n            continue\n"
                    + "        for v, p in g.get(n, []):\n            if d + p < dist.get(v, 1e18):\n                dist[v] = d + p\n                heapq.heappush(cola, (d + p, v))\n    return -1\n"));

    @Test
    void elCatalogoEsCoherente() {
        assertEquals(PYTHON.size(), Catalogo.TODOS.size(), "cada desafío tiene su solución de referencia en la prueba");
        HashSet<String> ids = new HashSet<>();
        for (Desafio d : Catalogo.TODOS) {
            assertTrue(ids.add(d.id()), "id repetido " + d.id());
            assertTrue(d.casos().size() >= 3, d.id());
            assertFalse(d.pista().isBlank(), d.id());
            assertTrue(d.inicio(Lenguaje.PYTHON).contains("def " + d.funcionPy() + "("), d.id());
            assertTrue(d.inicio(Lenguaje.JAVASCRIPT).contains("function " + d.funcionJs() + "("), d.id());
            assertNotNull(codice.ia.Json.leer(Verificador.casosJson(d)), d.id());
        }
        for (Desafio.Nivel n : Desafio.Nivel.values()) {
            assertTrue(Catalogo.TODOS.stream().anyMatch(d -> d.nivel() == n), "falta nivel " + n);
        }
        assertEquals("suma-pares", Catalogo.porId("suma-pares").id());
    }

    @Test
    void todasLasSolucionesDeReferenciaPasanEnPython() {
        assumeTrue(Verificador.encontrar(Lenguaje.PYTHON) != null, "Necesita Python 3");
        for (Desafio d : Catalogo.TODOS) {
            Verificador.Resultado r = Verificador.verificar(d, Lenguaje.PYTHON, PYTHON.get(d.id()), LIMITE);
            assertTrue(r.todoBien(), d.id() + ": " + r.pasados() + "/" + r.total() + " " + r.error() + " " + r.casos());
        }
    }

    @Test
    void unaSolucionIncompletaNoPasaYMuestraLoObtenido() {
        assumeTrue(Verificador.encontrar(Lenguaje.PYTHON) != null, "Necesita Python 3");
        Desafio d = Catalogo.porId("suma-pares");
        Verificador.Resultado r = Verificador.verificar(d, Lenguaje.PYTHON, d.inicio(Lenguaje.PYTHON), LIMITE);
        assertFalse(r.todoBien());
        assertEquals(0, r.pasados());
        assertEquals("null", r.casos().get(0).obtenido(), "devolvió None");
    }

    @Test
    void erroresDeSintaxisYExcepcionesSeExplican() {
        assumeTrue(Verificador.encontrar(Lenguaje.PYTHON) != null, "Necesita Python 3");
        Desafio d = Catalogo.porId("maximo");
        Verificador.Resultado sintaxis = Verificador.verificar(d, Lenguaje.PYTHON, "def maximo(numeros)\n    return 1\n", LIMITE);
        assertTrue(sintaxis.error().contains("SyntaxError"), sintaxis.error());
        Verificador.Resultado excepcion = Verificador.verificar(d, Lenguaje.PYTHON, "def maximo(numeros):\n    return 1 / 0\n", LIMITE);
        assertTrue(excepcion.casos().get(0).error().contains("ZeroDivisionError"));
        Verificador.Resultado conPrint = Verificador.verificar(d, Lenguaje.PYTHON,
                "def maximo(numeros):\n    print('depurando', numeros)\n    return max(numeros)\n", LIMITE);
        assertTrue(conPrint.todoBien(), "un print propio no confunde al verificador");
    }

    @Test
    void unBucleInfinitoSeCorta() {
        assumeTrue(Verificador.encontrar(Lenguaje.PYTHON) != null, "Necesita Python 3");
        Desafio d = Catalogo.porId("maximo");
        long inicio = System.nanoTime();
        Verificador.Resultado r = Verificador.verificar(d, Lenguaje.PYTHON, "def maximo(numeros):\n    while True:\n        pass\n",
                Duration.ofSeconds(2));
        assertTrue(r.error().contains("Tardó más de 2 s"), r.error());
        assertTrue((System.nanoTime() - inicio) / 1_000_000_000.0 < 6);
    }

    @Test
    void tambienEnJavaScript() {
        assumeTrue(Verificador.encontrar(Lenguaje.JAVASCRIPT) != null, "Necesita Node.js");
        Desafio frec = Catalogo.porId("frecuencias");
        String js = "function frecuencias(texto) {\n  const d = {};\n  for (const p of texto.toLowerCase().split(/\\s+/).filter(Boolean)) d[p] = (d[p] || 0) + 1;\n  return d;\n}\n";
        assertTrue(Verificador.verificar(frec, Lenguaje.JAVASCRIPT, js, LIMITE).todoBien());
        Desafio dos = Catalogo.porId("dos-sumas");
        String jsDos = "function dosSumas(numeros, objetivo) {\n  const v = new Map();\n  for (let i = 0; i < numeros.length; i++) {\n"
                + "    if (v.has(objetivo - numeros[i])) return [v.get(objetivo - numeros[i]), i];\n    v.set(numeros[i], i);\n  }\n}\n";
        assertTrue(Verificador.verificar(dos, Lenguaje.JAVASCRIPT, jsDos, LIMITE).todoBien());
        assertFalse(Verificador.verificar(dos, Lenguaje.JAVASCRIPT, dos.inicio(Lenguaje.JAVASCRIPT), LIMITE).todoBien());
    }

    @Test
    void leerSeparaLaSalidaDelArnes() {
        Verificador.Resultado r = Verificador.leer("hola\n" + Verificador.MARCA + "{\"i\":0,\"ok\":true,\"obtenido\":6}\n"
                + Verificador.MARCA + "{\"i\":1,\"ok\":false,\"obtenido\":[1,2]}\n", 2);
        assertEquals(2, r.casos().size());
        assertEquals(1, r.pasados());
        assertEquals("[1.0,2.0]".replace(".0", ""), r.casos().get(1).obtenido().replace(".0", ""));
        assertTrue(r.error().isEmpty());
        Verificador.Resultado vacio = Verificador.leer("Traceback: algo malo\n", 3);
        assertTrue(vacio.error().contains("Traceback"));
    }

    @Test
    void progresoYRacha(@TempDir Path carpeta) {
        Path archivo = carpeta.resolve("desafios.json");
        Progreso p = new Progreso(archivo);
        LocalDate hoy = LocalDate.of(2026, 10, 19);
        assertEquals(0, p.racha(hoy));
        p.marcar("a", "Python", hoy.minusDays(2));
        p.marcar("b", "Python", hoy.minusDays(1));
        assertEquals(2, p.racha(hoy), "hasta ayer cuenta");
        p.marcar("c", "JavaScript", hoy);
        assertEquals(3, p.racha(hoy));
        p.marcar("a", "JavaScript", hoy);
        assertEquals(3, p.cantidad(), "resolver otra vez no duplica");
        Progreso cargado = Progreso.cargar(archivo);
        assertTrue(cargado.resuelto("b"));
        assertEquals(3, cargado.racha(hoy));
        assertEquals(0, cargado.racha(hoy.plusDays(3)), "la racha se corta");
    }
}
