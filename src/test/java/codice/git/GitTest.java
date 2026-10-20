package codice.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitTest {
    @Test
    void leeLaCabezaYLosCambios() {
        String crudo = "## main...origin/main [ahead 2, behind 1]\0 M src/a.js\0?? nuevo con espacio.txt\0"
                + "R  b.js\0viejo.js\0 D borrado.css\0UU choque.txt\0";
        Git.Estado e = Git.leerEstado(crudo);
        assertEquals("main", e.rama());
        assertEquals("origin/main", e.remota());
        assertEquals(2, e.adelante());
        assertEquals(1, e.atras());
        assertEquals(5, e.cambios().size());
        assertEquals("modificado", e.cambios().get(0).etiqueta());
        assertEquals("nuevo con espacio.txt", e.cambios().get(1).ruta());
        assertEquals("nuevo", e.cambios().get(1).etiqueta());
        assertEquals("b.js", e.cambios().get(2).ruta());
        assertEquals("renombrado", e.cambios().get(2).etiqueta());
        assertEquals("borrado", e.cambios().get(3).etiqueta());
        assertEquals("conflicto", e.cambios().get(4).etiqueta());
    }

    @Test
    void ramaSinCommitsYSinRemota() {
        Git.Estado e = Git.leerEstado("## No commits yet on main\0?? a.txt\0");
        assertEquals("main", e.rama());
        assertEquals("", e.remota());
    }

    @Test
    void commitPushYPullContraUnRemotoLocal(@TempDir Path dir) throws Exception {
        Path proyecto = Files.createDirectories(dir.resolve("proyecto"));
        Git git = new Git(proyecto);
        assumeTrue(git.hayGit(), "Sin git en este equipo.");
        assertFalse(git.estado().repo());

        assertTrue(git.iniciar().ok());
        git.git("config", "user.name", "Prueba");
        git.git("config", "user.email", "prueba@ejemplo.com");
        Files.writeString(proyecto.resolve("hola.py"), "print('hola')\n");
        Files.writeString(proyecto.resolve("otro.txt"), "queda fuera\n");
        Git.Estado antes = git.estado();
        assertTrue(antes.repo());
        assertEquals("main", antes.rama());
        assertEquals(2, antes.cambios().size());
        assertTrue(git.diff(antes.cambios().get(0)).texto().contains("+"));

        // Un mensaje con comillas y punto y coma no corre nada: va como un argumento.
        assertTrue(git.commit("primer commit; echo \"no\"", List.of("hola.py")).ok());
        Git.Estado despues = git.estado();
        assertEquals(1, despues.cambios().size());
        assertEquals("otro.txt", despues.cambios().get(0).ruta());
        assertEquals("primer commit; echo \"no\"", git.git("log", "-1", "--format=%s").texto().strip());

        assertFalse(git.subir().ok(), "sin origin no se puede subir");
        Path remoto = dir.resolve("remoto.git");
        assertTrue(new Git(dir).git("init", "--bare", "-b", "main", remoto.toString()).ok());
        assertTrue(git.git("remote", "add", "origin", remoto.toString()).ok());
        Git.Salida push = git.subir();
        assertTrue(push.ok(), push.texto());
        assertEquals("origin/main", git.estado().remota());

        Files.writeString(proyecto.resolve("hola.py"), "print('hola de nuevo')\n");
        Git.Estado cambiado = git.estado();
        assertTrue(git.diff(cambiado.cambios().stream()
                .filter(c -> c.ruta().equals("hola.py")).findFirst().orElseThrow()).texto()
                .contains("+print('hola de nuevo')"));
        assertTrue(git.commit("segundo", List.of("hola.py")).ok());
        assertEquals(1, git.estado().adelante());
        assertTrue(git.subir().ok());
        assertEquals(0, git.estado().adelante());
        assertTrue(git.traer().ok());
    }

    @Test
    void sinMensajeNoHaceCommit(@TempDir Path dir) {
        Git git = new Git(dir);
        assertFalse(git.commit("  ", List.of("a")).ok());
        assertFalse(git.commit("algo", List.of()).ok());
    }
}
