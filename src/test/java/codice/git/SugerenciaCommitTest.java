package codice.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import codice.git.SugerenciaCommit.Archivo;
import codice.git.SugerenciaCommit.Sugerencia;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SugerenciaCommitTest {
    private static Archivo a(String ruta, String etiqueta, int mas, int menos) {
        return new Archivo(ruta, etiqueta, mas, menos);
    }

    @Test
    void archivoNuevoEsFeatConAlcanceDeSuCarpeta() {
        Sugerencia s = SugerenciaCommit.sugerir(List.of(
                a("src/main/java/codice/git/SugerenciaCommit.java", "nuevo", 120, 0),
                a("src/test/java/codice/git/SugerenciaCommitTest.java", "nuevo", 60, 0)), "main", "");
        assertEquals("feat", s.tipo());
        assertEquals("git", s.alcance());
        assertEquals("feat(git): agregar SugerenciaCommit", s.encabezado());
        assertTrue(s.mensaje().contains("- Agrega SugerenciaCommit.java (+120)"), s.mensaje());
        assertTrue(s.avisos().stream().anyMatch(x -> x.contains("directo en main")), s.avisos().toString());
    }

    @Test
    void laRamaDiceElTipoYLaHistoria() {
        Sugerencia s = SugerenciaCommit.sugerir(List.of(a("app/login.js", "modificado", 30, 4)),
                "fix/HU-42-login-lento", "");
        assertEquals("fix", s.tipo());
        assertEquals("HU-42", s.historia());
        assertTrue(s.mensaje().endsWith("Refs: HU-42"), s.mensaje());
        assertTrue(s.encabezado().startsWith("fix(login): corregir login"), s.encabezado());
        assertFalse(s.avisos().stream().anyMatch(x -> x.contains("directo en")));
    }

    @Test
    void laTareaActivaDaElAsuntoYSuHistoria() {
        Sugerencia s = SugerenciaCommit.sugerir(List.of(a("src/ui/Exportar.java", "modificado", 80, 10)),
                "desarrollo", "HU-7: Exportar el informe a PDF");
        assertEquals("feat(ui): exportar el informe a PDF", s.encabezado());
        assertEquals("HU-7", s.historia());
    }

    @Test
    void soloPruebasDocsOConfiguracion() {
        assertEquals("test", SugerenciaCommit.sugerir(List.of(a("src/test/java/a/CalculoTest.java", "modificado", 9, 1)),
                "", "").tipo());
        Sugerencia docs = SugerenciaCommit.sugerir(List.of(a("README.md", "modificado", 5, 2)), "", "");
        assertEquals("docs: actualizar README", docs.encabezado());
        assertEquals("build", SugerenciaCommit.sugerir(List.of(a("pom.xml", "modificado", 3, 1)), "", "").tipo());
        assertEquals("ci", SugerenciaCommit.sugerir(List.of(a(".github/workflows/ci.yml", "nuevo", 20, 0)), "", "")
                .tipo());
    }

    @Test
    void cambioChicoEsArregloYBorrarEsRefactor() {
        assertEquals("fix", SugerenciaCommit.sugerir(List.of(a("lib/precio.py", "modificado", 2, 2)), "", "").tipo());
        Sugerencia borrar = SugerenciaCommit.sugerir(List.of(a("lib/viejo.py", "borrado", 0, 90)), "", "");
        assertEquals("refactor", borrar.tipo());
        assertTrue(borrar.asunto().startsWith("eliminar viejo"), borrar.asunto());
    }

    @Test
    void avisaCuandoConvieneDividir() {
        Sugerencia s = SugerenciaCommit.sugerir(List.of(
                a("src/app/pago.ts", "modificado", 40, 5),
                a("docs/pagos.md", "nuevo", 30, 0),
                a("package.json", "modificado", 2, 1)), "feat/pagos", "");
        assertTrue(s.avisos().stream().anyMatch(x -> x.contains("conviene dividirlo en 3 commits")), s.avisos().toString());
        assertTrue(s.avisos().stream().anyMatch(x -> x.contains("sin tocar pruebas")), s.avisos().toString());
    }

    @Test
    void avisaSecretosYCommitsGrandes() {
        List<Archivo> muchos = new ArrayList<>();
        for (int i = 0; i < 18; i++) {
            muchos.add(a("src/modulo/Clase" + i + ".java", "modificado", 30, 10));
        }
        muchos.add(a(".env", "nuevo", 3, 0));
        Sugerencia s = SugerenciaCommit.sugerir(muchos, "feat/HU-3", "");
        assertTrue(s.avisos().stream().anyMatch(x -> x.contains(".env")), s.avisos().toString());
        assertTrue(s.avisos().stream().anyMatch(x -> x.startsWith("Commit grande")), s.avisos().toString());
        assertTrue(s.cuerpo().size() <= 8);
        assertTrue(s.cuerpo().get(s.cuerpo().size() - 1).startsWith("…y "), s.cuerpo().toString());
        assertTrue(s.encabezado().length() <= 64, s.encabezado());
    }

    @Test
    void reconoceHistoriasSinConfundirseConPalabras() {
        assertEquals("HU-12", SugerenciaCommit.historia("feature/HU-12-exportar"));
        assertEquals("JIRA-123", SugerenciaCommit.historia("arreglo [JIRA-123] del login"));
        assertEquals("", SugerenciaCommit.historia("sprint 3 con utf-8 y v2"));
        assertEquals("", SugerenciaCommit.historia(""));
    }

    @Test
    void leeNumstatYRegistro() {
        Map<String, int[]> n = Git.leerNumstat("12\t3\tsrc/a.js\n-\t-\timg/logo.png\n");
        assertEquals(12, n.get("src/a.js")[0]);
        assertEquals(-1, n.get("img/logo.png")[0]);
        List<Git.Registro> r = Git.leerRegistro("abc1234\u001f2026-10-16T10:15:00-03:00\u001ffeat(ui): botón\u001e\n"
                + "def5678\u001fmal\u001fx\u001e");
        assertEquals(1, r.size());
        assertEquals("feat(ui): botón", r.get(0).asunto());
    }

    @Test
    void contraUnRepositorioDeVerdad(@TempDir Path dir) throws Exception {
        Git git = new Git(dir);
        assumeTrue(git.hayGit(), "Sin git en este equipo.");
        assertTrue(git.iniciar().ok());
        git.git("config", "user.name", "Prueba");
        git.git("config", "user.email", "prueba@ejemplo.com");
        Files.writeString(dir.resolve("a.py"), "uno\ndos\n");
        assertTrue(git.commit("feat: inicio", List.of("a.py")).ok());
        Files.writeString(dir.resolve("a.py"), "uno\ntres\ncuatro\n");
        Files.writeString(dir.resolve("b.py"), "x\ny\nz\n");
        List<Archivo> archivos = git.conLineas(git.estado().cambios());
        Archivo modificado = archivos.stream().filter(x -> x.ruta().equals("a.py")).findFirst().orElseThrow();
        Archivo nuevo = archivos.stream().filter(x -> x.ruta().equals("b.py")).findFirst().orElseThrow();
        assertEquals(2, modificado.agregadas());
        assertEquals(1, modificado.borradas());
        assertEquals(3, nuevo.agregadas());
        List<Git.Registro> semana = git.registro(LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        assertEquals(1, semana.size());
        assertEquals("feat: inicio", semana.get(0).asunto());
    }
}
