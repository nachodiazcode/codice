package codice.arquitectura;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.arquitectura.Detector.Hallazgo;
import codice.arquitectura.Detector.Informe;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DetectorTest {
    private static final Path RAIZ = Path.of("/proyecto");

    private static Informe analizar(String... rutaYTexto) {
        Map<Path, String> textos = new LinkedHashMap<>();
        for (int i = 0; i < rutaYTexto.length; i += 2) {
            textos.put(RAIZ.resolve(rutaYTexto[i]), rutaYTexto[i + 1]);
        }
        return Detector.analizarTextos(textos, RAIZ);
    }

    private static List<Hallazgo> de(Informe informe, Patron patron) {
        return informe.porPatron().getOrDefault(patron, List.of());
    }

    @Test
    void reconoceLosCreacionales() {
        Informe i = analizar("src/motor/Motor.java", """
                public final class Motor {
                    private static final Motor UNICO = new Motor();
                    private Motor() {
                    }
                    public static Motor unico() {
                        return UNICO;
                    }
                }
                """, "src/notas/Nota.java", """
                public final class Nota {
                    public static Nota nueva(String titulo) {
                        return new Nota();
                    }
                    public static Nota vacia() {
                        return new Nota();
                    }
                }
                """, "src/pedido/PedidoBuilder.java", """
                public class Pedido {
                    public Pedido conCliente(String c) { this.c = c; return this; }
                    public Pedido conTotal(int t) { this.t = t; return this; }
                    public Pedido build() { return this; }
                }
                """);
        assertEquals("Motor", de(i, Patron.SINGLETON).get(0).tipo());
        assertTrue(de(i, Patron.SINGLETON).get(0).senal().contains("UNICO"));
        assertTrue(de(i, Patron.FABRICA).stream().noneMatch(h -> h.tipo().equals("Motor")), "un singleton no es fábrica");
        assertTrue(de(i, Patron.FABRICA).get(0).senal().contains("Nota.nueva(…)"), de(i, Patron.FABRICA).toString());
        assertEquals("Pedido", de(i, Patron.BUILDER).get(0).tipo());
    }

    @Test
    void reconoceObserverCommandYStrategy() {
        Informe i = analizar("src/tema/Tema.java", """
                public class Tema {
                    private final List<Runnable> oyentes = new ArrayList<>();
                    public void alCambiar(Runnable r) { oyentes.add(r); }
                    void avisar() {
                        for (Runnable r : oyentes) {
                            r.run();
                        }
                    }
                }
                """, "src/pagos/Pago.java", """
                public interface MedioDePago {
                    long cobrar(long monto);
                }
                class Tarjeta implements MedioDePago {
                    public long cobrar(long monto) { return monto; }
                }
                class Transferencia implements MedioDePago {
                    public long cobrar(long monto) { return monto + 1; }
                }
                """, "src/ui/acciones.ts", """
                export interface Comando {
                  ejecutar(): void;
                }
                """);
        assertEquals(1, de(i, Patron.OBSERVADOR).size());
        assertEquals(5, de(i, Patron.OBSERVADOR).get(0).linea());
        Hallazgo estrategia = de(i, Patron.ESTRATEGIA).get(0);
        assertEquals("MedioDePago", estrategia.tipo());
        assertTrue(estrategia.senal().contains("Tarjeta, Transferencia"), estrategia.senal());
        assertTrue(de(i, Patron.COMANDO).stream().anyMatch(h -> h.tipo().equals("Comando")));
    }

    @Test
    void reconoceEstructuralesEInyeccion() {
        Informe i = analizar("src/datos/Fuente.java", """
                public interface Fuente {
                    String leer();
                }
                """, "src/datos/ConCache.java", """
                public class ConCache implements Fuente {
                    private final Fuente interna;
                    public ConCache(Fuente interna) {
                        this.interna = interna;
                    }
                    public String leer() { return interna.leer(); }
                }
                """, "src/git/Git.java", """
                public final class Git {
                    public Salida estado() { return correr(new ProcessBuilder("git", "status")); }
                    public Salida commit() { return null; }
                    public Salida subir() { return null; }
                    public Salida traer() { return null; }
                    public Salida diff() { return null; }
                }
                """, "src/tiempo/Almacen.java", """
                public final class Almacen {
                    public void guardar() throws IOException { Files.writeString(archivo, "x"); }
                    public static Almacen cargar(Path p) { return null; }
                }
                """, "src/tiempo/Sesion.java", """
                public record Sesion(LocalDateTime inicio, LocalDateTime fin) {
                }
                """);
        Hallazgo decorador = de(i, Patron.DECORADOR).get(0);
        assertEquals("ConCache", decorador.tipo());
        assertTrue(de(i, Patron.INYECCION).stream().anyMatch(h -> h.tipo().equals("ConCache")));
        assertTrue(de(i, Patron.FACHADA).get(0).senal().contains("ProcessBuilder"), de(i, Patron.FACHADA).toString());
        assertEquals("Almacen", de(i, Patron.REPOSITORIO).get(0).tipo());
        assertEquals("Sesion", de(i, Patron.VALOR).get(0).tipo());
    }

    @Test
    void reconoceTemplateMethodEnClaseAbstracta() {
        Informe i = analizar("src/informes/Informe.java", """
                public abstract class Informe {
                    public final String generar() {
                        return encabezado() + cuerpo();
                    }
                    protected abstract String cuerpo();
                    private String encabezado() { return "#"; }
                }
                """);
        assertEquals("Informe", de(i, Patron.PLANTILLA).get(0).tipo());
    }

    @Test
    void avisaAntipatrones() {
        StringBuilder enorme = new StringBuilder("public class Ventana {\n");
        for (int k = 0; k < 65; k++) {
            enorme.append("    void metodo").append(k).append("() {\n        x();\n    }\n");
        }
        enorme.append("    void decidir(Object o) {\n");
        for (int k = 0; k < 5; k++) {
            enorme.append("        if (o instanceof String) { }\n");
        }
        enorme.append("    }\n    void crear(int a, int b, int c, int d, int e, int f, int g) {\n    }\n}\n");
        String copia = """
                class %s {
                    private static String escapar(String t) {
                        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                    }
                }
                """;
        Informe i = analizar("src/ui/Ventana.java", enorme.toString(),
                "src/ui/A.java", copia.formatted("A"), "src/ui/B.java", copia.formatted("B"));
        assertTrue(de(i, Patron.OBJETO_DIOS).get(0).senal().contains("métodos"), de(i, Patron.OBJETO_DIOS).toString());
        assertEquals("crear(…) recibe 7 parámetros", de(i, Patron.PARAMETROS).get(0).senal());
        assertEquals(1, de(i, Patron.TIPOS_A_MANO).size());
        List<Hallazgo> dup = de(i, Patron.DUPLICADO);
        assertEquals(2, dup.size());
        assertTrue(dup.get(0).senal().startsWith("escapar() igual en 2 archivos"), dup.get(0).senal());
    }

    @Test
    void noSeEngañaConComentariosNiTextosNiPruebas() {
        Informe i = analizar("src/Nada.java", """
                // class Falso { private Falso() {} static Falso UNO; }
                public class Nada {
                    String s = "class Otro { private Otro() {} static Otro x; }";
                }
                """, "src/test/java/MotorTest.java", """
                public final class MotorTest {
                    private static final MotorTest UNO = new MotorTest();
                    private MotorTest() {}
                }
                """);
        assertTrue(de(i, Patron.SINGLETON).isEmpty(), i.hallazgos().toString());
        assertEquals(1, i.archivos());
        assertEquals(1, i.tipos());
    }

    @Test
    void entiendePythonYKotlin() {
        Informe i = analizar("app/config.py", """
                from dataclasses import dataclass

                class Configuracion:
                    _instancia = None
                    def __new__(cls):
                        if cls._instancia is None:
                            cls._instancia = super().__new__(cls)
                        return cls._instancia

                @dataclass(frozen=True)
                class Punto:
                    x: int
                    y: int
                """, "app/Registro.kt", """
                object Registro {
                    fun anotar(texto: String) { }
                }
                data class Usuario(val nombre: String)
                """);
        assertTrue(de(i, Patron.SINGLETON).stream().anyMatch(h -> h.tipo().equals("Configuracion")));
        assertTrue(de(i, Patron.SINGLETON).stream().anyMatch(h -> h.tipo().equals("Registro")));
        assertTrue(de(i, Patron.VALOR).stream().anyMatch(h -> h.tipo().equals("Punto")));
        assertTrue(de(i, Patron.VALOR).stream().anyMatch(h -> h.tipo().equals("Usuario")));
    }

    @Test
    void reconoceElEstiloDeArquitectura() {
        assertEquals("Hexagonal (puertos y adaptadores)", Detector.estilo(List.of(
                RAIZ.resolve("src/domain/Pedido.java"), RAIZ.resolve("src/adapters/web/Api.java"),
                RAIZ.resolve("src/ports/Pagos.java")), RAIZ).nombre());
        assertEquals("Por capas (MVC / N capas)", Detector.estilo(List.of(
                RAIZ.resolve("app/controllers/UserController.java"), RAIZ.resolve("app/services/UserService.java"),
                RAIZ.resolve("app/models/User.java")), RAIZ).nombre());
        Detector.Estilo codice = Detector.estilo(List.of(
                RAIZ.resolve("src/main/java/codice/tiempo/Nota.java"), RAIZ.resolve("src/main/java/codice/git/Git.java"),
                RAIZ.resolve("src/main/java/codice/radar/Radar.java"), RAIZ.resolve("src/main/java/codice/ui/Ventana.java"),
                RAIZ.resolve("src/test/java/codice/git/GitTest.java")), RAIZ);
        assertEquals("Por funcionalidad, con capa de interfaz aparte", codice.nombre());
        assertTrue(codice.senales().containsAll(List.of("tiempo", "git", "radar", "ui")), codice.senales().toString());
        assertEquals("Sin una estructura marcada",
                Detector.estilo(List.of(RAIZ.resolve("main.py")), RAIZ).nombre());
    }

    @Test
    void elInformeEnMarkdown() {
        Informe i = analizar("src/tiempo/Sesion.java", "public record Sesion(int a) {\n}\n");
        String md = i.aMarkdown(RAIZ);
        assertTrue(md.startsWith("# Arquitectura del proyecto"));
        assertTrue(md.contains("## Objeto valor (record) (1)"), md);
        assertTrue(md.contains("`Sesion` — src/tiempo/Sesion.java:1"), md);
        assertFalse(md.contains("/proyecto/"), md);
    }
}
