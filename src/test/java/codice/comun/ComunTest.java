package codice.comun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import codice.editor.Ejecutable;
import java.awt.Color;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComunTest {
    @Test
    void escribeYReemplazaSinDejarTemporales(@TempDir Path dir) throws IOException {
        Path archivo = dir.resolve("sub/carpeta/datos.json");
        ArchivoSeguro.escribir(archivo, "uno");
        ArchivoSeguro.escribir(archivo, "dos ñ");
        assertEquals("dos ñ", Files.readString(archivo));
        try (Stream<Path> hijos = Files.list(archivo.getParent())) {
            assertEquals(1, hijos.count(), "no deben quedar .tmp");
        }
    }

    @Test
    void conservaPermisosYEnlaces(@TempDir Path dir) throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Path real = dir.resolve("script.sh");
        Files.writeString(real, "echo hola\n");
        Files.setPosixFilePermissions(real, PosixFilePermissions.fromString("rwxr-x---"));
        Path enlace = Files.createSymbolicLink(dir.resolve("atajo.sh"), real);

        ArchivoSeguro.escribir(enlace, "echo chao\n");

        assertTrue(Files.isSymbolicLink(enlace), "el enlace sigue siendo enlace");
        assertEquals("echo chao\n", Files.readString(real));
        assertEquals("rwxr-x---", PosixFilePermissions.toString(Files.getPosixFilePermissions(real)));
    }

    @Test
    void siFallaElOriginalQuedaIntacto(@TempDir Path dir) throws IOException {
        Path carpetaComoArchivo = dir.resolve("ocupado");
        Files.createDirectories(carpetaComoArchivo.resolve("dentro"));
        // El destino es una carpeta con contenido: mover encima falla y no debe quedar basura.
        assertThrows(IOException.class, () -> ArchivoSeguro.escribir(carpetaComoArchivo, "x"));
        assertTrue(Files.isDirectory(carpetaComoArchivo.resolve("dentro")));
        try (Stream<Path> hijos = Files.list(dir)) {
            assertEquals(1, hijos.count());
        }
    }

    @Test
    void htmlEscapaTodo() {
        assertEquals("a &lt;b&gt; &amp; &quot;c&quot; &#39;d&#39;", Html.escapar("a <b> & \"c\" 'd'"));
        assertEquals("uno<br>dos &lt;3", Html.conSaltos("uno\ndos <3"));
        assertEquals("", Html.escapar(null));
        assertEquals("ff6fae", Html.hex(new Color(0xFF6FAE)));
    }

    @Test
    void comandoParaEjecutarConRutasRaras() {
        Path py = Path.of("/tmp/mi 'código'.py");
        assertEquals("python3 '/tmp/mi '\\''código'\\''.py'", Ejecutable.comando(py, false));
        assertEquals("node \"/tmp/a \"\"b\"\".js\"", Ejecutable.comando(Path.of("/tmp/a \"b\".js"), true));
        assertNull(Ejecutable.comando(Path.of("/tmp/nota.txt"), false));
        assertFalse(Ejecutable.comando(Path.of("/tmp/x.sh"), false).isBlank());
    }
}
