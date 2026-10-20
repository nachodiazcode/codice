package codice.pizarra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import codice.git.Git;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PizarraTest {
    private static Historia hu(String id, String titulo, String columna, String autor) {
        return new Historia(id, titulo, "", 3, "", null, columna, 1, autor, Instant.now());
    }

    @Test
    void guardaYLeeHistorias(@TempDir Path dir) throws Exception {
        Pizarra p = new Pizarra(dir);
        p.guardar(hu("HU-AAAA", "Login con \"comillas\"", "haciendo", "Ana"));
        p.guardar(hu("HU-BBBB", "Carrito", "por-hacer", "Ana"));
        List<Historia> todas = p.historias();
        assertEquals(2, todas.size());
        assertEquals("HU-BBBB", todas.get(0).id(), "Por hacer va antes que Haciendo");
        assertEquals("Login con \"comillas\"", todas.get(1).titulo());
        p.borrar("HU-BBBB");
        assertEquals(1, p.historias().size());
        p.sprint("Sprint 7", LocalDate.of(2026, 10, 20));
        assertEquals("Sprint 7", p.sprint());
        assertEquals(LocalDate.of(2026, 10, 20), p.finSprint());
        assertTrue(Pizarra.nuevoId().matches("HU-[2-9A-Z]{4}"));
    }

    @Test
    void cuentaLosCambiosDeOtrosYNoLosPropios() {
        Historia a = hu("HU-1111", "Login", "por-hacer", "Ana");
        Historia movida = a.mover("hecho", 1, "Ana");
        Historia nueva = hu("HU-2222", "Pagos", "por-hacer", "Beto");
        List<String> d = Pizarra.diferencias(Map.of(a.id(), a), Map.of(movida.id(), movida, nueva.id(), nueva), "Beto");
        assertEquals(1, d.size());
        assertTrue(d.get(0).contains("Ana movió HU-1111 «Login» a Hecho"));
    }

    @Test
    void avisaVencimientos() {
        LocalDate hoy = LocalDate.of(2026, 10, 8);
        Historia vencida = new Historia("HU-V", "Vieja", "", 1, "Ana", hoy.minusDays(2), "haciendo", 1, "", null);
        Historia hoyMismo = new Historia("HU-H", "Hoy", "", 1, "", hoy, "por-hacer", 1, "", null);
        Historia hecha = new Historia("HU-X", "Lista", "", 1, "", hoy.minusDays(9), "hecho", 1, "", null);
        List<String> avisos = Pizarra.vencimientos(List.of(vencida, hoyMismo, hecha), hoy);
        assertEquals(2, avisos.size());
        assertTrue(avisos.get(0).contains("venció hace 2 días (Ana)"));
        assertTrue(avisos.get(1).contains("vence hoy"));
    }

    @Test
    void dosPersonasCompartenLaPizarraSinTocarElCodigo(@TempDir Path dir) throws Exception {
        assumeTrue(new Git(dir).hayGit(), "Sin git en este equipo.");
        Path remoto = dir.resolve("github.git");
        Git raiz = new Git(dir);
        assertTrue(raiz.git("init", "-q", "--bare", "-b", "main", remoto.toString()).ok());

        Path ana = dir.resolve("ana");
        Files.createDirectories(ana);
        Git gAna = new Git(ana);
        gAna.git("init", "-q", "-b", "main");
        gAna.git("config", "user.name", "Ana");
        gAna.git("config", "user.email", "ana@ejemplo.com");
        Files.writeString(ana.resolve("app.js"), "console.log(1);\n");
        gAna.git("add", "-A");
        gAna.git("commit", "-q", "-m", "inicio");
        gAna.git("remote", "add", "origin", remoto.toString());
        gAna.git("push", "-q", "-u", "origin", "main");
        Files.writeString(ana.resolve("app.js"), "console.log(2); // a medias\n");

        Path beto = dir.resolve("beto");
        assertTrue(raiz.git("clone", "-q", remoto.toString(), beto.toString()).ok());
        Git gBeto = new Git(beto);
        gBeto.git("config", "user.name", "Beto");
        gBeto.git("config", "user.email", "beto@ejemplo.com");

        Sincronia sAna = new Sincronia(ana, dir.resolve("casa-ana"));
        Sincronia sBeto = new Sincronia(beto, dir.resolve("casa-beto"));

        // Ana crea dos historias y sincroniza.
        Pizarra pAna = new Pizarra(sAna.preparar());
        pAna.guardar(hu("HU-AAAA", "Login", "por-hacer", "Ana"));
        pAna.guardar(hu("HU-BBBB", "Carrito", "por-hacer", "Ana"));
        Sincronia.Resultado r = sAna.sincronizar();
        assertTrue(r.ok(), r.mensaje());
        assertTrue(r.compartida());

        // Beto las recibe y ve quién las hizo.
        Pizarra pBeto = new Pizarra(sBeto.preparar());
        Map<String, Historia> antes = Map.of();
        assertTrue(sBeto.sincronizar().ok());
        Map<String, Historia> despues = pBeto.porId();
        assertEquals(2, despues.size());
        assertEquals(2, Pizarra.diferencias(antes, despues, "Beto").size());

        // A la vez: Beto mueve Login y Ana edita Carrito. Son archivos distintos y se unen solos.
        pBeto.guardar(despues.get("HU-AAAA").mover("haciendo", 1, "Beto"));
        Historia carrito = pAna.porId().get("HU-BBBB");
        pAna.guardar(new Historia(carrito.id(), "Carrito de compras", "", 5, "Ana", null, carrito.columna(), 1,
                "Ana", Instant.now()));
        assertTrue(sBeto.sincronizar().ok());
        Map<String, Historia> fotoAna = pAna.porId();
        assertTrue(sAna.sincronizar().ok(), "Ana trae lo de Beto y sube lo suyo");
        Map<String, Historia> ahoraAna = pAna.porId();
        assertEquals("haciendo", ahoraAna.get("HU-AAAA").columna());
        assertEquals("Carrito de compras", ahoraAna.get("HU-BBBB").titulo());
        List<String> avisosAna = Pizarra.diferencias(fotoAna, ahoraAna, "Ana");
        assertEquals(List.of("Beto movió HU-AAAA «Login» a Haciendo"), avisosAna);

        // Choque: los dos mueven la misma historia. Gana quien sincroniza último.
        assertTrue(sBeto.sincronizar().ok());
        pBeto.guardar(pBeto.porId().get("HU-BBBB").mover("revision", 1, "Beto"));
        pAna.guardar(pAna.porId().get("HU-BBBB").mover("hecho", 1, "Ana"));
        assertTrue(sBeto.sincronizar().ok());
        Sincronia.Resultado choque = sAna.sincronizar();
        assertTrue(choque.ok(), choque.mensaje());
        assertEquals("hecho", pAna.porId().get("HU-BBBB").columna());
        assertTrue(sBeto.sincronizar().ok());
        assertEquals("hecho", pBeto.porId().get("HU-BBBB").columna());

        // El código de Ana sigue igual: misma rama y su cambio a medias sin tocar.
        assertEquals("main", gAna.git("rev-parse", "--abbrev-ref", "HEAD").texto().strip());
        assertEquals("console.log(2); // a medias\n", Files.readString(ana.resolve("app.js")));
        assertFalse(Files.exists(ana.resolve("historias")));
        assertEquals(" M app.js", gAna.git("status", "--short").texto().stripTrailing());
    }

    @Test
    void losMensajesLleganAlOtro(@TempDir Path dir) throws Exception {
        assumeTrue(new Git(dir).hayGit(), "Sin git en este equipo.");
        Path remoto = dir.resolve("github.git");
        Git raiz = new Git(dir);
        raiz.git("init", "-q", "--bare", "-b", "main", remoto.toString());
        Path ana = Files.createDirectories(dir.resolve("ana"));
        Git gAna = new Git(ana);
        gAna.git("init", "-q", "-b", "main");
        gAna.git("config", "user.name", "Ana");
        gAna.git("config", "user.email", "a@e.com");
        Files.writeString(ana.resolve("a.txt"), "a\n");
        gAna.git("add", "-A");
        gAna.git("commit", "-q", "-m", "inicio");
        gAna.git("remote", "add", "origin", remoto.toString());
        gAna.git("push", "-q", "-u", "origin", "main");
        Path beto = dir.resolve("beto");
        raiz.git("clone", "-q", remoto.toString(), beto.toString());

        Sincronia sAna = new Sincronia(ana, dir.resolve("casa-ana"));
        Sincronia sBeto = new Sincronia(beto, dir.resolve("casa-beto"));
        Pizarra pAna = new Pizarra(sAna.preparar());
        pAna.escribir("Ana", "¿Quién revisa el login? \"urgente\"");
        Thread.sleep(5);
        pAna.escribir("Ana", "Yo tomo el carrito");
        assertTrue(sAna.sincronizar().ok());

        Pizarra pBeto = new Pizarra(sBeto.preparar());
        assertTrue(sBeto.sincronizar().ok());
        List<Pizarra.Mensaje> recibidos = pBeto.mensajes();
        assertEquals(2, recibidos.size());
        assertEquals("¿Quién revisa el login? \"urgente\"", recibidos.get(0).texto());
        assertEquals("Ana", recibidos.get(0).autor());
        pBeto.escribir("Beto", "Yo lo reviso");
        assertTrue(sBeto.sincronizar().ok());
        assertTrue(sAna.sincronizar().ok());
        assertEquals("Yo lo reviso", pAna.mensajes().get(2).texto());
    }

    @Test
    void sinGitQuedaSoloEnEsteEquipo(@TempDir Path dir) throws Exception {
        Path proyecto = Files.createDirectories(dir.resolve("suelto"));
        Sincronia s = new Sincronia(proyecto, dir.resolve("casa"));
        Pizarra p = new Pizarra(s.preparar());
        p.guardar(hu("HU-CCCC", "Algo", "por-hacer", "Yo"));
        Sincronia.Resultado r = s.sincronizar();
        assertTrue(r.ok());
        assertFalse(r.compartida());
        assertEquals(1, new Pizarra(s.preparar()).historias().size());
    }
}
