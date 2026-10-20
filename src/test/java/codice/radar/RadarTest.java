package codice.radar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.IndiceProyecto;
import codice.editor.Lenguaje;
import codice.radar.Radar.Hallazgo;
import codice.radar.Regla.Gravedad;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RadarTest {
    private static final Path RUTA = Path.of("/proyecto/src/app.js");

    private static List<Hallazgo> de(Regla regla, Radar.Archivo a) {
        return a.hallazgos().stream().filter(h -> h.regla() == regla).toList();
    }

    private static Radar.Archivo js(String texto) {
        return Radar.analizar(RUTA, texto, Lenguaje.JAVASCRIPT);
    }

    @Test
    void pendientesConSuGravedad() {
        Radar.Archivo a = js("// TODO: cambiar esto\nconst x = 1; // FIXME rompe con null\n# no es js\n/* HACK temporal */\nconst todo = 3;\n");
        List<Hallazgo> p = de(Regla.PENDIENTE, a);
        assertEquals(3, p.size());
        assertEquals(Gravedad.INFO, p.get(0).gravedad());
        assertEquals("TODO: cambiar esto", p.get(0).detalle());
        assertEquals(Gravedad.AVISO, p.get(1).gravedad());
        assertEquals(2, p.get(1).linea());
    }

    @Test
    void secretosSeDetectanSinMostrarElValor() {
        String secreto = "abcd1234efgh5678";
        Radar.Archivo a = js("const apiKey = \"" + secreto + "\";\nconst otra = process.env.CLAVE;\n"
                + "const password = \"changeme-ejemplo\";\nconst aws = 'AKIAABCDEFGHIJKLMNOP';\n"
                + "const miToken = '" + secreto + "';\nconst corto = {secret: 'abc'};\n");
        List<Hallazgo> s = de(Regla.SECRETO, a);
        assertEquals(List.of(1, 4, 5), s.stream().map(Hallazgo::linea).toList());
        assertTrue(s.get(0).detalle().startsWith("apiKey"));
        for (Hallazgo h : s) {
            assertEquals(Gravedad.ALERTA, h.gravedad());
            assertFalse(h.detalle().contains(secreto), h.detalle());
            assertFalse(h.detalle().contains("AKIA"), h.detalle());
        }
    }

    @Test
    void constantesRutasYDireccionesNoSonSecretos() {
        Radar.Archivo a = Radar.analizar(Path.of("/p/tema.xml"),
                "<style token=\"RESERVED_WORD\"/>\n<x token=\"RESERVED_WORD_2\"/>\n<y token=\"mi_variable_3\"/>\nconst clave = 'https://api.ejemplo.com/v1/x1';\n"
                        + "const secret = './ruta/a/archivo2.pem';\nconst password = 'soloPalabrasLargas';\nconst token = 'a1b2c3d4e5f6';\n",
                Lenguaje.XML);
        assertEquals(List.of(7), de(Regla.SECRETO, a).stream().map(Hallazgo::linea).toList());
    }

    @Test
    void unCatchConComentarioEsUnaDecisionNoUnDescuido() {
        Radar.Archivo a = js("try { a(); } catch (e) {\n  // La selección ya no existe: no hay nada que hacer.\n}\n"
                + "try { b(); } catch (e) { /* ignorado a propósito */ }\ntry { c(); } catch (e) {}\n");
        assertEquals(List.of(5), de(Regla.CATCH_VACIO, a).stream().map(Hallazgo::linea).toList());
        Radar.Archivo py = Radar.analizar(Path.of("/p/a.py"), "try:\n    f()\nexcept ValueError:\n    pass  # esperado\ntry:\n    g()\nexcept KeyError:\n    pass\n", Lenguaje.PYTHON);
        assertEquals(1, de(Regla.CATCH_VACIO, py).size());
        assertEquals(7, de(Regla.CATCH_VACIO, py).get(0).linea());
    }

    @Test
    void unEnvYLosEjemplosNoSeMarcan() {
        assertTrue(Radar.analizar(Path.of("/p/.env"), "API_KEY=\"abcd1234efgh5678\"\n", Lenguaje.ENTORNO)
                .hallazgos().isEmpty());
        assertTrue(Radar.analizar(Path.of("/p/config.example"), "token = \"abcd1234efgh5678\"\n", Lenguaje.TEXTO)
                .hallazgos().isEmpty());
    }

    @Test
    void erroresTragados() {
        Radar.Archivo a = js("try { a(); } catch (e) {}\ntry { b(); } catch (e) {\n  console.error(e);\n}\ntry { c(); } catch {\n}\n");
        List<Hallazgo> v = de(Regla.CATCH_VACIO, a);
        assertEquals(List.of(1, 5), v.stream().map(Hallazgo::linea).toList());
        Radar.Archivo java = Radar.analizar(Path.of("/p/A.java"), "class A {\n  void f() {\n    try { g(); } catch (Exception e) { }\n  }\n}\n", Lenguaje.JAVA);
        assertEquals(3, de(Regla.CATCH_VACIO, java).get(0).linea());
        Radar.Archivo py = Radar.analizar(Path.of("/p/a.py"), "try:\n    f()\nexcept ValueError:\n    pass\ntry:\n    g()\nexcept: pass\ntry:\n    h()\nexcept KeyError as e:\n    print(e)\n", Lenguaje.PYTHON);
        assertEquals(2, de(Regla.CATCH_VACIO, py).size());
    }

    @Test
    void restosDeDepuracionSaltanLasPruebas() {
        String texto = "console.log('hola');\nconst x = 1;\ndebugger;\n// console.log('comentado');\nconst s = \"console.log(1)\";\n";
        assertEquals(List.of(1, 3), de(Regla.DEPURACION, js(texto)).stream().map(Hallazgo::linea).toList());
        assertTrue(de(Regla.DEPURACION, Radar.analizar(Path.of("/p/src/app.test.js"), texto, Lenguaje.JAVASCRIPT)).isEmpty());
        assertTrue(de(Regla.DEPURACION, Radar.analizar(Path.of("/p/tests/a.js"), texto, Lenguaje.JAVASCRIPT)).isEmpty());
        assertEquals(1, de(Regla.DEPURACION, Radar.analizar(Path.of("/p/a.py"), "print('x')\nx = 1\n", Lenguaje.PYTHON)).size());
        assertEquals(1, de(Regla.DEPURACION, Radar.analizar(Path.of("/p/A.java"), "class A { void f() { System.out.println(1); } }", Lenguaje.JAVA)).size());
    }

    @Test
    void igualdadFlojaYVar() {
        Radar.Archivo a = js("if (a == b) {}\nif (a === b) {}\nif (a != b) {}\nif (a == null) {}\nif (a !== b) {}\nvar viejo = 1;\nlet nuevo = 2;\nconst s = 'a == b';\n");
        assertEquals(List.of(1, 3), de(Regla.IGUALDAD_FLOJA, a).stream().map(Hallazgo::linea).toList());
        assertEquals(List.of(6), de(Regla.VAR_ANTIGUO, a).stream().map(Hallazgo::linea).toList());
        assertTrue(de(Regla.VAR_ANTIGUO, Radar.analizar(Path.of("/p/a.py"), "var = 3\n", Lenguaje.PYTHON)).isEmpty());
    }

    private static String funcion(String nombre, int lineasDeRelleno) {
        StringBuilder sb = new StringBuilder("function " + nombre + "(a) {\n");
        for (int i = 0; i < lineasDeRelleno; i++) {
            sb.append("  const x").append(i).append(" = a + ").append(i).append(";\n");
        }
        return sb.append("  return a;\n}\n").toString();
    }

    @Test
    void funcionesLargasConSuGravedad() {
        Radar.Archivo a = js(funcion("corta", 10) + funcion("larga", 70) + funcion("enorme", 160));
        List<Hallazgo> l = de(Regla.FUNCION_LARGA, a);
        assertEquals(2, l.size());
        assertEquals(Gravedad.AVISO, l.get(0).gravedad());
        assertTrue(l.get(0).detalle().startsWith("larga: 7"), l.get(0).detalle());
        assertEquals(Gravedad.ALERTA, l.get(1).gravedad());
        assertEquals(3, a.funciones().size());
        Radar.Funcion corta = a.funciones().get(0);
        assertEquals("corta", corta.nombre());
        assertEquals(1, corta.linea());
        assertEquals(13, corta.longitud());
        assertEquals(1, corta.complejidad());
    }

    @Test
    void complejidadYAnidacion() {
        StringBuilder sb = new StringBuilder("function f(x) {\n");
        for (int i = 0; i < 16; i++) {
            sb.append("  if (x > ").append(i).append(" && x < 99) { x++; }\n");
        }
        sb.append("}\n");
        Radar.Archivo a = js(sb.toString());
        List<Hallazgo> c = de(Regla.COMPLEJIDAD, a);
        assertEquals(1, c.size());
        assertEquals(Gravedad.ALERTA, c.get(0).gravedad(), c.get(0).detalle());
        assertEquals(33, a.funciones().get(0).complejidad());

        String profundo = "function g(a) {\n if (a) {\n  for (;;) {\n   while (a) {\n    if (a) {\n     if (a) {\n      a();\n     }\n    }\n   }\n  }\n }\n}\n";
        Radar.Archivo b = js(profundo);
        assertEquals(5, b.funciones().get(0).anidacion());
        assertEquals(1, de(Regla.ANIDACION, b).size());
    }

    @Test
    void comentariosYCadenasNoCuentanComoCodigo() {
        String texto = "function f() {\n  // if (a) { for (;;) { while (b) {\n  const s = \"if (x) { if (y) {\";\n  const t = `{ { { ${1} }`;\n  /* if if if { */\n  return 1;\n}\nfunction g() {\n  return 2;\n}\n";
        Radar.Archivo a = js(texto);
        assertEquals(2, a.funciones().size());
        assertEquals(7, a.funciones().get(0).longitud());
        assertEquals(1, a.funciones().get(0).complejidad());
        assertEquals(0, a.funciones().get(0).anidacion());
        assertEquals(3, a.funciones().get(1).longitud());
    }

    @Test
    void pythonSeMideConLaSangria() {
        StringBuilder sb = new StringBuilder("def larga(x):\n");
        for (int i = 0; i < 65; i++) {
            sb.append("    y").append(i).append(" = x\n");
        }
        sb.append("\n\ndef corta(x):\n    if x:\n        for i in x:\n            if i and x:\n                pass\n    return 1\n");
        Radar.Archivo a = Radar.analizar(Path.of("/p/a.py"), sb.toString(), Lenguaje.PYTHON);
        assertEquals(2, a.funciones().size());
        assertEquals(66, a.funciones().get(0).longitud(), "la línea def y 65 de cuerpo");
        assertEquals(1, de(Regla.FUNCION_LARGA, a).size());
        Radar.Funcion corta = a.funciones().get(1);
        assertEquals("corta", corta.nombre());
        assertEquals(6, corta.longitud());
        assertEquals(4, corta.complejidad());
        assertEquals(3, corta.anidacion(), "if > for > if");
    }

    @Test
    void javaDistingueMetodosSinCuerpo() {
        String texto = "interface I {\n  void a();\n}\nclass C {\n  public int doble(int x) {\n    return x * 2;\n  }\n  abstract void b();\n}\n";
        Radar.Archivo a = Radar.analizar(Path.of("/p/C.java"), texto, Lenguaje.JAVA);
        assertEquals(List.of("doble"), a.funciones().stream().map(Radar.Funcion::nombre).toList());
        assertEquals(3, a.funciones().get(0).longitud());
    }

    @Test
    void lineasLargasYArchivosGrandes() {
        String larga = "const x = '" + "a".repeat(300) + "';\n";
        assertEquals(1, de(Regla.LINEA_LARGA, js(larga)).size());
        assertTrue(Radar.analizar(RUTA, "a".repeat(6000), Lenguaje.JAVASCRIPT).hallazgos().isEmpty(), "minificado: se omite");
        String grande = "const a = 1;\n".repeat(1300);
        List<Hallazgo> g = de(Regla.ARCHIVO_GRANDE, js(grande));
        assertEquals(1, g.size());
        assertEquals(Gravedad.AVISO, g.get(0).gravedad());
        assertEquals(Gravedad.ALERTA, de(Regla.ARCHIVO_GRANDE, js("const a = 1;\n".repeat(3100))).get(0).gravedad());
    }

    @Test
    void topePorReglaYArchivo() {
        String texto = "var a = 1;\n".repeat(100);
        assertEquals(25, de(Regla.VAR_ANTIGUO, js(texto)).size());
    }

    @Test
    void entradasVaciasONulas() {
        assertTrue(Radar.analizar(RUTA, "", Lenguaje.JAVASCRIPT).hallazgos().isEmpty());
        assertTrue(Radar.analizar(RUTA, null, Lenguaje.JAVASCRIPT).hallazgos().isEmpty());
        assertTrue(Radar.analizar(RUTA, "const a = 1;", null).hallazgos().isEmpty());
    }

    @Test
    void proyectoCompletoConInformeYProgreso(@TempDir Path raiz) throws Exception {
        Files.createDirectories(raiz.resolve("src"));
        Files.createDirectories(raiz.resolve("node_modules/x"));
        Files.writeString(raiz.resolve("src/a.js"), "// TODO: algo\nvar x = 1;\nconst apiKey = 'abcd1234efgh5678';\n" + funcion("larga", 70));
        Files.writeString(raiz.resolve("src/b.py"), "def f():\n    return 1\n");
        Files.writeString(raiz.resolve("node_modules/x/i.js"), "var a = 1;\n");
        Files.write(raiz.resolve("src/logo.png"), new byte[] {0, 1, 2});
        Files.writeString(raiz.resolve("src/gigante.js"), "// TODO\n" + "x".repeat((int) Radar.MAXIMO_BYTES + 5));

        List<Path> archivos = IndiceProyecto.listar(raiz);
        List<Integer> avances = new ArrayList<>();
        Informe informe = Radar.analizarProyecto(raiz, archivos, avances::add, null);

        assertEquals(2, informe.archivos(), "a.js y b.py; node_modules, binarios y gigantes quedan fuera");
        assertEquals(3, informe.funciones() + 1);
        assertEquals(100, avances.get(avances.size() - 1));
        assertEquals(1, informe.porRegla().get(Regla.SECRETO));
        assertEquals(1, informe.porRegla().get(Regla.FUNCION_LARGA));
        assertEquals(1, informe.cuenta(Gravedad.ALERTA));
        assertEquals("larga", informe.peoresFunciones().get(0).nombre());
        assertTrue(informe.puntaje() < 100 && informe.puntaje() >= 0);
        assertEquals("src/a.js", informe.relativa(raiz.resolve("src/a.js")));

        String md = informe.aMarkdown(true);
        assertTrue(md.startsWith("# Radar de calidad"));
        assertTrue(md.contains("Posible secreto en el código"));
        assertTrue(md.contains("Por qué importa"));
        assertTrue(md.contains("src/a.js:3"));
        assertFalse(md.contains("abcd1234efgh5678"), "el informe jamás repite un secreto");
        assertFalse(informe.aMarkdown(false).contains("Por qué importa"));
    }

    @Test
    void cancelarDetieneElAnalisis(@TempDir Path raiz) throws Exception {
        for (int i = 0; i < 30; i++) {
            Files.writeString(raiz.resolve("f" + i + ".js"), "var a = " + i + ";\n");
        }
        AtomicInteger vistos = new AtomicInteger();
        Informe informe = Radar.analizarProyecto(raiz, IndiceProyecto.listar(raiz), null, () -> vistos.incrementAndGet() > 5);
        assertTrue(informe.archivos() <= 5, String.valueOf(informe.archivos()));
    }

    @Test
    void puntajeYVeredicto() {
        Informe limpio = new Informe(Path.of("/p"), List.of(), 3, 500, 1, List.of(), 4);
        assertEquals(100, limpio.puntaje());
        assertEquals("Muy sano", limpio.veredicto());
        List<Hallazgo> muchos = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            muchos.add(new Hallazgo(Regla.SECRETO, Gravedad.ALERTA, Path.of("/p/a.js"), i + 1, "x"));
        }
        Informe malo = new Informe(Path.of("/p"), muchos, 3, 500, 1, List.of(), 4);
        assertEquals(0, malo.puntaje());
        assertEquals("Necesita cariño", malo.veredicto());
        Informe grande = new Informe(Path.of("/p"), muchos.subList(0, 3), 300, 100_000, 1, List.of(), 400);
        assertTrue(grande.puntaje() > 95, "repartido por cada mil líneas");
    }
}
