package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NuevoProyectoTest {
    @Test
    void vacioEsSoloLaCarpeta(@TempDir Path dir) throws Exception {
        NuevoProyecto.Creado c = NuevoProyecto.crear(dir, "limpio", null);
        assertTrue(Files.isDirectory(c.carpeta()));
        assertNull(c.principal());
        try (Stream<Path> hijos = Files.list(c.carpeta())) {
            assertEquals(0, hijos.count());
        }
    }

    @Test
    void conOficioTraeSuArchivoReadmeYGitignore(@TempDir Path dir) throws Exception {
        NuevoProyecto.Creado c = NuevoProyecto.crear(dir, "tienda", Oficio.PYTHON);
        assertEquals("principal.py", c.principal().getFileName().toString());
        assertEquals(Oficio.PYTHON.plantilla(), Files.readString(c.principal()));
        assertTrue(Files.readString(c.carpeta().resolve("README.md")).startsWith("# tienda"));
        assertTrue(Files.readString(c.carpeta().resolve(".gitignore")).contains("__pycache__/"));
        assertTrue(Files.readString(c.carpeta().resolve(".gitignore")).contains(".env"));
    }

    @Test
    void cuidaLosNombres(@TempDir Path dir) throws Exception {
        assertNotNull(NuevoProyecto.problema(dir, " "));
        assertNotNull(NuevoProyecto.problema(dir, "../fuera"));
        assertNotNull(NuevoProyecto.problema(dir, "a/b"));
        NuevoProyecto.crear(dir, "lleno", Oficio.JAVA);
        assertNotNull(NuevoProyecto.problema(dir, "lleno"));
        assertThrows(IOException.class, () -> NuevoProyecto.crear(dir, "lleno", null));
        Files.createDirectories(dir.resolve("vacia"));
        assertNull(NuevoProyecto.problema(dir, "vacia"), "una carpeta vacía se puede usar");
        assertEquals("mi-proyecto", NuevoProyecto.nombreLibre(dir, "Mi Proyecto"));
        Files.createDirectories(dir.resolve("mi-proyecto"));
        assertEquals("mi-proyecto-2", NuevoProyecto.nombreLibre(dir, "Mi Proyecto"));
    }
}
