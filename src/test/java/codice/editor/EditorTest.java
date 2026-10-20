package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorTest {
    @Test
    void reconoceLosLenguajesDelTaller() {
        assertEquals(Lenguaje.JSX, Lenguaje.porNombre("Contador.jsx"));
        assertEquals("JSX · React", Lenguaje.JSX.etiqueta(Path.of("src/Contador.jsx")));
        assertEquals(Lenguaje.TSX, Lenguaje.porNombre("Lista.tsx"));
        assertEquals(Lenguaje.TYPESCRIPT, Lenguaje.porNombre("app.component.ts"));
        assertTrue(Lenguaje.TYPESCRIPT.etiqueta(Path.of("src/app/app.component.ts")).contains("Angular"));
        assertEquals(Lenguaje.JAVASCRIPT, Lenguaje.porNombre("tailwind.config.js"));
        assertTrue(Lenguaje.JAVASCRIPT.etiqueta(Path.of("tailwind.config.js")).contains("Tailwind"));
        assertEquals(Lenguaje.VUE, Lenguaje.porNombre("App.vue"));
        assertEquals(Lenguaje.SVELTE, Lenguaje.porNombre("Contador.svelte"));
        assertEquals(Lenguaje.SASS, Lenguaje.porNombre("estilos.scss"));
        assertEquals(Lenguaje.SASS, Lenguaje.porNombre("estilos.sass"));
        assertEquals(Lenguaje.PHP, Lenguaje.porNombre("functions.php"));
        assertTrue(Lenguaje.PHP.etiqueta(Path.of("wp-content/themes/codice/functions.php")).contains("WordPress"));
        assertTrue(Lenguaje.PHP.etiqueta(Path.of("wp-config.php")).contains("WordPress"));
        assertEquals(Lenguaje.JAVA, Lenguaje.porNombre("Main.java"));
        assertEquals(Lenguaje.PYTHON, Lenguaje.porNombre("principal.py"));
        assertEquals(Lenguaje.HTML, Lenguaje.porNombre("index.html"));
        assertEquals(Lenguaje.ENTORNO, Lenguaje.porNombre(".env.local"));
    }

    @Test
    void conservaElFinDeLineaYLaCodificacion() {
        assertEquals("\r\n", TextoArchivo.detectarFin("a\r\nb\r\n"));
        assertEquals("\n", TextoArchivo.detectarFin("a\nb\n"));
        assertEquals("\r", TextoArchivo.detectarFin("a\rb\r"));
        byte[] crlf = "<?php\r\necho \"hola\";\r\n".getBytes(StandardCharsets.UTF_8);
        TextoArchivo leido = TextoArchivo.leer(crlf);
        assertFalse(leido.binario);
        assertEquals("\r\n", leido.finLinea);
        assertEquals("UTF-8", leido.codificacion);
        assertEquals("<?php\necho \"hola\";\n", leido.texto);
        byte[] escrito = TextoArchivo.escribir(leido.texto, leido.finLinea, leido.codificacion);
        assertEquals("<?php\r\necho \"hola\";\r\n", new String(escrito, StandardCharsets.UTF_8));
        byte[] latin = new byte[] {(byte) 0xF1};
        TextoArchivo raro = TextoArchivo.leer(latin);
        assertEquals("ISO-8859-1", raro.codificacion);
        assertEquals("ñ", raro.texto);
    }

    @Test
    void unArchivoBinarioNoSeAbreComoTexto() {
        assertTrue(TextoArchivo.leer(new byte[] {0x00, 0x01, 0x02}).binario);
    }

    @Test
    void comentaYDescomentaRespetandoLaSangria() {
        assertEquals("  // const a = 1;", Comentarios.alternarLinea("  const a = 1;", "//", null));
        assertEquals("  const a = 1;", Comentarios.alternarLinea("  // const a = 1;", "//", null));
        assertEquals("  /* .saludo {} */", Comentarios.alternarLinea("  .saludo {}", "/*", "*/"));
        assertEquals("  .saludo {}", Comentarios.alternarLinea("  /* .saludo {} */", "/*", "*/"));
        assertEquals("hola", Comentarios.alternarLinea("hola", null, null));
    }

    @Test
    void laBusquedaDifusaPrefiereElNombreYToleraAcentos() {
        assertTrue(BusquedaDifusa.puntaje("Contador.jsx", "cont") > 0);
        assertEquals(0, BusquedaDifusa.puntaje("estilos.scss", "xyz"));
        assertTrue(BusquedaDifusa.puntaje("canción.php", "cancion") > 0);
        Path raiz = Path.of("/proyecto");
        List<Path> archivos = List.of(
                raiz.resolve("src/app/app.component.ts"),
                raiz.resolve("src/Contador.jsx"),
                raiz.resolve("package-lock.json"));
        List<BusquedaDifusa.Coincidencia> mejores = BusquedaDifusa.mejores(archivos, raiz, "cont", 10);
        assertEquals("src/Contador.jsx", mejores.get(0).etiqueta());
        assertTrue(BusquedaDifusa.mejores(archivos, raiz, "", 10).stream()
                .noneMatch(c -> c.etiqueta().endsWith("package-lock.json")));
    }

    @Test
    void elIndiceSaltaDependenciasYLasSubidasDeWordPress(@TempDir Path raiz) throws Exception {
        Files.createDirectories(raiz.resolve("src"));
        Files.writeString(raiz.resolve("src/main.ts"), "export const a = 1;\n");
        Files.createDirectories(raiz.resolve("node_modules/react"));
        Files.writeString(raiz.resolve("node_modules/react/index.js"), "module.exports = {};\n");
        Files.createDirectories(raiz.resolve("wp-content/uploads"));
        Files.writeString(raiz.resolve("wp-content/uploads/foto.php"), "<?php\n");
        Files.createDirectories(raiz.resolve("wp-content/themes/codice"));
        Files.writeString(raiz.resolve("wp-content/themes/codice/functions.php"), "<?php\n");
        Files.write(raiz.resolve("src/logo.png"), new byte[] {(byte) 0x89, 0x50});

        List<Path> archivos = IndiceProyecto.listar(raiz);
        assertTrue(archivos.stream().anyMatch(p -> p.endsWith("main.ts")));
        assertTrue(archivos.stream().anyMatch(p -> p.endsWith("functions.php")));
        assertTrue(archivos.stream().noneMatch(p -> p.toString().contains("node_modules")));
        assertTrue(archivos.stream().noneMatch(p -> p.toString().contains("uploads")));
        assertTrue(archivos.stream().noneMatch(p -> p.endsWith("logo.png")));
        assertTrue(IndiceProyecto.ignorarDirectorio(raiz.resolve("node_modules")));
    }
}
