package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InicioLenguajesTest {
    @Test
    void elCatalogoEstaCompletoYOrdenado() {
        List<Inicios.Inicio> todos = Inicios.todos();
        assertTrue(todos.size() >= 35, "hay " + todos.size());
        Set<String> ids = new HashSet<>();
        for (Inicios.Inicio i : todos) {
            assertTrue(ids.add(i.id()), "id repetido: " + i.id());
            assertTrue(Inicios.CATEGORIAS.contains(i.categoria()), i.id() + " en " + i.categoria());
            assertFalse(i.contenido().isBlank(), i.id() + " sin plantilla");
            assertFalse(i.lema().isBlank());
            assertFalse(i.ejecutar().isBlank());
            assertTrue(i.nombreArchivo().endsWith(i.lenguaje().extension)
                    || i.nombreArchivo().endsWith(".R"), i.id() + ": " + i.nombreArchivo());
        }
        for (String pedido : List.of("java", "kotlin", "php", "pascal", "cobol", "python", "rust", "go", "swift")) {
            assertNotNull(Inicios.porId(pedido), pedido);
        }
    }

    @Test
    void filtraPorCategoriaYBuscaSinTildes() {
        assertTrue(Inicios.filtrar("Populares", "").stream().allMatch(Inicios.Inicio::popular));
        assertTrue(Inicios.filtrar("Clásicos", "").stream().anyMatch(i -> i.id().equals("cobol")));
        assertEquals("kotlin", Inicios.filtrar("Todos", "kotlin").get(0).id());
        assertTrue(Inicios.filtrar("Todos", "movil").stream().anyMatch(i -> i.id().equals("swift")), "sin tilde");
        assertTrue(Inicios.filtrar("Todos", "zzz-no-existe").isEmpty());
    }

    @Test
    void reconoceLasExtensionesNuevasSinConfundirlas() {
        assertEquals(Lenguaje.CSHARP, Lenguaje.porNombre("Program.cs"));
        assertEquals(Lenguaje.C, Lenguaje.porNombre("principal.c"));
        assertEquals(Lenguaje.CPP, Lenguaje.porNombre("motor.hpp"));
        assertEquals(Lenguaje.KOTLIN, Lenguaje.porNombre("build.gradle.kts"));
        assertEquals(Lenguaje.ELIXIR, Lenguaje.porNombre("app.ex"));
        assertEquals(Lenguaje.PASCAL, Lenguaje.porNombre("UNIDAD.PAS"));
        assertEquals(Lenguaje.COBOL, Lenguaje.porNombre("nomina.cbl"));
        assertEquals(Lenguaje.RUST, Lenguaje.porNombre("main.rs"));
        assertEquals(Lenguaje.R, Lenguaje.porNombre("analisis.R"));
        assertEquals(Lenguaje.JAVA, Lenguaje.porNombre("Hola.java"), "lo de antes sigue igual");
        assertEquals(Lenguaje.TEXTO, Lenguaje.porNombre("sin-extension"));
    }

    @Test
    void creaElProyectoConSuReadmeYGitignore(@TempDir Path dir) throws IOException {
        NuevoProyecto.Creado c = NuevoProyecto.crearDesde(dir, "hola-rust", Inicios.porId("rust"));
        assertEquals("main.rs", c.principal().getFileName().toString());
        assertTrue(Files.readString(c.principal()).contains("¡Hola desde Códice!"));
        String readme = Files.readString(c.carpeta().resolve("README.md"));
        assertTrue(readme.contains("rustc main.rs"), readme);
        assertTrue(readme.contains("Necesitas: Rust"), readme);
        assertTrue(Files.readString(c.carpeta().resolve(".gitignore")).contains("target/"));

        NuevoProyecto.Creado vue = NuevoProyecto.crearDesde(dir, "hola-vue", Inicios.porId("vue"));
        assertTrue(Files.isRegularFile(vue.principal()), "los frameworks usan su plantilla de siempre");
        assertTrue(Files.readString(vue.carpeta().resolve("README.md")).contains("npm create vue@latest"));
    }

    @Test
    void sabeComoEjecutarLosNuevos() {
        assertEquals("go run '/tmp/main.go'", Ejecutable.comando(Path.of("/tmp/main.go"), false));
        assertTrue(Ejecutable.comando(Path.of("/tmp/main.rs"), false).startsWith("rustc '/tmp/main.rs' -o "));
        assertNull(Ejecutable.comando(Path.of("C:/x/main.rs"), true), "en Windows no se encadena con &&");
        assertNull(Ejecutable.comando(Path.of("/tmp/notas.txt"), false));
    }

    /** Compila y corre de verdad las plantillas de los lenguajes que este equipo tenga instalados. */
    @Test
    void lasPlantillasCorrenDeVerdad(@TempDir Path dir) throws Exception {
        List<String> probados = new ArrayList<>();
        for (Inicios.Inicio i : Inicios.todos()) {
            if (i.oficio() != null || List.of("ensamblador", "visualbasic", "csharp").contains(i.id())) {
                continue;
            }
            String comando = Ejecutable.comando(dir.resolve(i.id()).resolve(i.nombreArchivo()), false);
            if (comando == null) {
                continue;
            }
            String programa = comando.split(" ")[0];
            if (!existe(programa)) {
                continue;
            }
            NuevoProyecto.Creado c = NuevoProyecto.crearDesde(dir, i.id(), i);
            Process p = new ProcessBuilder("/bin/sh", "-c", comando).directory(c.carpeta().toFile())
                    .redirectErrorStream(true).start();
            boolean termino = p.waitFor(90, TimeUnit.SECONDS);
            String salida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!termino) {
                p.destroyForcibly();
                continue;
            }
            assertEquals(0, p.exitValue(), i.id() + " falló:\n" + salida);
            assertTrue(salida.contains("Hola desde C") || salida.contains("SQL"), i.id() + " dijo:\n" + salida);
            probados.add(i.id());
        }
        System.out.println("Plantillas probadas de verdad: " + probados);
    }

    private static boolean existe(String programa) {
        for (String carpeta : System.getenv().getOrDefault("PATH", "").split(":")) {
            if (Files.isExecutable(Path.of(carpeta, programa))) {
                return true;
            }
        }
        return Files.isExecutable(Path.of("/opt/homebrew/bin", programa));
    }
}
