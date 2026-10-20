package codice.resumen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.git.Git;
import codice.tiempo.Almacen;
import codice.tiempo.Nota;
import codice.tiempo.Sesion;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ResumenSemanalTest {
    private static final LocalDate LUNES = LocalDate.of(2026, 10, 12);

    @Test
    void juntaHorasCommitsEntregasYRetro() {
        Almacen a = Almacen.enMemoria();
        a.proyecto(new Almacen.Proyecto("/p/web", 0, 20_000, 0));
        a.agregar(new Sesion(LUNES.atTime(9, 0), LUNES.atTime(12, 0), "/p/web", "", Sesion.Tipo.ACTIVO));
        a.agregar(new Sesion(LUNES.plusDays(2).atTime(9, 0), LUNES.plusDays(2).atTime(10, 30), "/p/web", "",
                Sesion.Tipo.FOCO));
        a.agregar(new Sesion(LUNES.minusDays(3).atTime(9, 0), LUNES.minusDays(3).atTime(18, 0), "/p/web", "",
                Sesion.Tipo.ACTIVO)); // Semana anterior: no cuenta.
        LocalDateTime ahora = LUNES.plusDays(4).atTime(18, 0);
        a.guardarNota(Nota.nueva("Entregar maqueta", "", LUNES.plusDays(3).atTime(12, 0), "/p/web", 0, ahora)
                .conHecha(true));
        a.guardarNota(Nota.nueva("Informe", "", LUNES.plusDays(1).atTime(12, 0), "/p/web", 0, ahora));
        a.guardarNota(Nota.nueva("Demo al cliente", "", LUNES.plusDays(14).atTime(10, 0), "/p/web", 0, ahora));

        Map<String, List<Git.Registro>> commits = new LinkedHashMap<>();
        commits.put("web", List.of(
                new Git.Registro("a1", LUNES.atTime(11, 0), "fix(login): corregir sesión"),
                new Git.Registro("a2", LUNES.atTime(12, 0), "fix: otro arreglo"),
                new Git.Registro("a3", LUNES.atTime(13, 0), "fix(api): tercer arreglo"),
                new Git.Registro("a4", LUNES.atTime(14, 0), "feat(ui): botón nuevo"),
                new Git.Registro("a5", LUNES.atTime(15, 0), "cambios varios")));

        ResumenSemanal.Texto t = ResumenSemanal.armar(LUNES, a, commits, ahora);
        assertEquals("Códice · Resumen semanal del 12 al 18 de octubre", t.asunto());
        String c = t.cuerpo();
        assertTrue(c.contains("4 h 30 min en 1 proyecto · valor estimado $ 90.000 CLP"), c);
        assertTrue(c.contains("· web — 4 h 30 min"), c);
        assertTrue(c.contains("COMMITS (5)"), c);
        assertTrue(c.contains("feat 1 · fix 3 · otros 1"), c);
        assertTrue(c.contains("· login: corregir sesión"), c);
        assertTrue(c.contains("✓ Entregar maqueta"), c);
        assertTrue(c.contains("✗ Informe — atrasada"), c);
        assertFalse(c.contains("Demo al cliente"), c); // Vence en más de 7 días.
        assertTrue(c.contains("más arreglos (3) que funciones (1)"), c);
        assertTrue(c.contains("Día más productivo"), c);
    }

    @Test
    void semanaVaciaNoRompe() {
        ResumenSemanal.Texto t = ResumenSemanal.armar(LUNES, Almacen.enMemoria(), Map.of(), LUNES.atTime(10, 0));
        assertTrue(t.cuerpo().contains("Sin horas registradas"));
        assertTrue(t.cuerpo().contains("Sin commits"));
        assertTrue(t.cuerpo().contains("Sin entregas con fecha"));
    }

    @Test
    void borradorDeCorreoCodificadoYRecortado() {
        URI uri = Correo.borrador("yo@ejemplo.com", "Resumen · semana", "Línea 1\nLínea & 2");
        String s = uri.toString();
        assertTrue(s.startsWith("mailto:yo@ejemplo.com?subject=Resumen%20%C2%B7%20semana&body="), s);
        assertTrue(s.contains("%0D%0A"), s);
        assertTrue(s.contains("%26"), s);
        assertFalse(s.contains("+"), s);

        String largo = "x".repeat(100) + "\n";
        String cuerpo = largo.repeat(40);
        assertFalse(Correo.cabe(cuerpo));
        String recortado = java.net.URLDecoder.decode(Correo.borrador("", "a", cuerpo).toString(),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(recortado.contains("quedó copiado"));
        assertTrue(recortado.length() < 2000);
        assertTrue(Correo.borrador("no es correo", "a", "b").toString().startsWith("mailto:?subject="));
    }

    @Test
    void validaDirecciones() {
        assertTrue(Correo.valido("ana.perez@empresa.cl"));
        assertFalse(Correo.valido("ana@"));
        assertFalse(Correo.valido("a@b.c, otro@x.com"));
        assertFalse(Correo.valido(null));
    }
}
