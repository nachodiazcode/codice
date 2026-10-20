package codice.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClonacionTest {
    @Test
    void entiendeLasFormasDePegarUnRepo() {
        assertEquals("https://github.com/nachodiazcode/codice.git", Clonacion.normalizar("nachodiazcode/codice"));
        assertEquals("https://github.com/nachodiazcode/codice.git",
                Clonacion.normalizar(" https://github.com/nachodiazcode/codice "));
        assertEquals("https://github.com/nachodiazcode/codice.git",
                Clonacion.normalizar("https://github.com/nachodiazcode/codice.git"));
        assertEquals("https://github.com/vitejs/vite.git",
                Clonacion.normalizar("https://github.com/vitejs/vite/tree/main/packages"));
        assertEquals("git@github.com:nachodiazcode/codice.git", Clonacion.normalizar("git@github.com:nachodiazcode/codice.git"));
        assertEquals("https://gitlab.com/grupo/sub/proyecto.git",
                Clonacion.normalizar("https://gitlab.com/grupo/sub/proyecto.git"));
    }

    @Test
    void rechazaLoQuePodriaEngañarAGit() {
        for (String malo : new String[] {"", "   ", "-u./script.sh", "--upload-pack=touch x", "ext::sh -c touch",
                "file:///etc", "http://github.com/a/b", "https://github.com/solo", "https://github.com/a/../b",
                "git clone https://github.com/a/b", "a b/c", null}) {
            assertNull(Clonacion.normalizar(malo), String.valueOf(malo));
        }
    }

    @Test
    void elNombreDeLaCarpeta() {
        assertEquals("codice", Clonacion.carpeta("https://github.com/nachodiazcode/codice.git"));
        assertEquals("codice", Clonacion.carpeta("git@github.com:nachodiazcode/codice.git"));
        assertEquals("proyecto", Clonacion.carpeta("https://gitlab.com/grupo/sub/proyecto"));
        assertTrue(Clonacion.deGithub("https://github.com/a/b.git"));
        assertFalse(Clonacion.deGithub("https://gitlab.com/a/b.git"));
    }

    @Test
    void clonaDeVerdadYNoPisaUnaCarpetaExistente(@TempDir Path dir) throws Exception {
        Path origen = Files.createDirectories(dir.resolve("origen"));
        Git git = new Git(origen);
        assumeTrue(git.hayGit(), "Sin git en este equipo.");
        assertTrue(git.iniciar().ok());
        git.git("config", "user.name", "Prueba");
        git.git("config", "user.email", "prueba@ejemplo.com");
        Files.writeString(origen.resolve("index.html"), "<h1>hola</h1>\n");
        assertTrue(git.commit("feat: inicio", List.of("index.html")).ok());

        Path destino = dir.resolve("copia");
        // Un repo local (no de GitHub) va por git clone, sin red.
        Git.Salida s = new Git(dir).clonar(origen.toString(), destino);
        assertTrue(s.ok(), s.texto());
        assertEquals("<h1>hola</h1>\n", Files.readString(destino.resolve("index.html")));
        assertFalse(new Git(dir).clonar(origen.toString(), destino).ok(), "no se clona encima de algo que existe");
    }
}
