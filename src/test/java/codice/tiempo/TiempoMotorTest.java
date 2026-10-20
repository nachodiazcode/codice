package codice.tiempo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.tiempo.Entregas.Estado;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TiempoMotorTest {
    private static final LocalDateTime LUN = LocalDateTime.of(2026, 10, 19, 9, 0);

    private static LocalDateTime t(int minutos) {
        return LUN.plusMinutes(minutos);
    }

    // ---------------------------------------------------------------- Medidor

    @Test
    void elMedidorJuntaLatidosCercanosEnUnaSesion() {
        Medidor m = Medidor.estandar();
        for (int i = 0; i <= 10; i++) {
            assertTrue(m.latido(t(i), "/p/web").isEmpty());
        }
        assertEquals(Duration.ofMinutes(10), m.enCurso());
        assertTrue(m.activo(t(11)));
        assertFalse(m.activo(t(14)));
        List<Sesion> cerradas = m.latido(t(30), "/p/web");
        assertEquals(1, cerradas.size());
        assertEquals(t(0), cerradas.get(0).inicio());
        assertEquals(t(10), cerradas.get(0).fin());
        assertEquals(Sesion.Tipo.ACTIVO, cerradas.get(0).tipo());
    }

    @Test
    void cambiarDeProyectoCierraLaSesion() {
        Medidor m = Medidor.estandar();
        for (int i = 0; i <= 5; i++) {
            m.latido(t(i), "/p/a");
        }
        List<Sesion> cerradas = m.latido(t(6), "/p/b");
        assertEquals("/p/a", cerradas.get(0).proyecto());
        assertEquals(Duration.ofMinutes(5), cerradas.get(0).duracion());
        for (int i = 7; i <= 10; i++) {
            assertTrue(m.latido(t(i), "/p/b").isEmpty());
        }
        assertEquals("/p/b", m.cerrar().get(0).proyecto());
        assertTrue(m.cerrar().isEmpty());
    }

    @Test
    void unaPulsacionSueltaNoEsUnaSesion() {
        Medidor m = Medidor.estandar();
        m.latido(t(0), "/p");
        assertTrue(m.cerrar().isEmpty());
        m.latido(t(0), "/p");
        assertTrue(m.revisar(t(1)).isEmpty());
        assertTrue(m.revisar(t(10)).isEmpty(), "dura 0 s: no cuenta");
    }

    @Test
    void revisarCierraLaSesionAbandonada() {
        Medidor m = Medidor.estandar();
        for (int i = 0; i <= 8; i++) {
            m.latido(t(i), "/p");
        }
        assertTrue(m.revisar(t(9)).isEmpty());
        List<Sesion> s = m.revisar(t(11));
        assertEquals(1, s.size());
        assertEquals(t(8), s.get(0).fin());
    }

    // ---------------------------------------------------------------- Finanzas

    @Test
    void pesosHorasYGanancia() {
        assertEquals("$ 0", Finanzas.clp(0));
        assertEquals("$ 950", Finanzas.clp(950));
        assertEquals("$ 12.500", Finanzas.clp(12_500));
        assertEquals("$ 1.234.567", Finanzas.clp(1_234_567));
        assertEquals("-$ 1.200", Finanzas.clp(-1_200));
        assertEquals(15_000, Finanzas.valor(Duration.ofHours(1), 15_000));
        assertEquals(7_500, Finanzas.valor(Duration.ofMinutes(30), 15_000));
        assertEquals(0, Finanzas.valor(Duration.ZERO, 15_000));
        assertEquals(20_000, Finanzas.gananciaPorHora(400_000, Duration.ofHours(20)));
        assertEquals(0, Finanzas.gananciaPorHora(400_000, Duration.ofSeconds(10)));
        assertEquals("2 h 05 min", Finanzas.horas(Duration.ofMinutes(125)));
        assertEquals("45 min", Finanzas.horas(Duration.ofMinutes(45)));
        assertEquals("0 min", Finanzas.horas(Duration.ZERO));
        assertEquals("25:00", Finanzas.reloj(Duration.ofMinutes(25)));
        assertEquals("04:07", Finanzas.reloj(Duration.ofSeconds(247)));
    }

    @Test
    void boletaDeHonorarios() {
        Finanzas.Boleta b = Finanzas.deBruto(1_000_000, 15.25);
        assertEquals(152_500, b.retencion());
        assertEquals(847_500, b.liquido());
        Finanzas.Boleta inversa = Finanzas.deLiquido(847_500, 15.25);
        assertEquals(1_000_000, inversa.bruto());
        assertEquals(847_500, inversa.liquido());
        assertEquals(100_000, Finanzas.deBruto(100_000, 0).liquido());
        assertThrows(IllegalArgumentException.class, () -> Finanzas.deLiquido(1_000, 100));
    }

    // ---------------------------------------------------------------- Reportes

    private static Sesion s(int desde, int hasta, String proyecto, Sesion.Tipo tipo, String nota) {
        return new Sesion(t(desde), t(hasta), proyecto, nota, tipo);
    }

    @Test
    void unPomodoroYLaActividadQueCoincidenNoSeCuentanDosVeces() {
        List<Sesion> sesiones = List.of(
                s(0, 60, "/p/a", Sesion.Tipo.ACTIVO, ""),
                s(10, 35, "/p/a", Sesion.Tipo.FOCO, "n1"),
                s(50, 80, "/p/a", Sesion.Tipo.ACTIVO, ""),
                s(0, 30, "/p/b", Sesion.Tipo.ACTIVO, ""));
        assertEquals(Duration.ofMinutes(80), Reportes.tiempo(sesiones, "/p/a", t(-60), t(600)));
        assertEquals(Duration.ofMinutes(30), Reportes.tiempo(sesiones, "/p/b", t(-60), t(600)));
        assertEquals(Duration.ofMinutes(80), Reportes.tiempo(sesiones, null, t(-60), t(600)),
                "el reloj no corre doble: lo de «b» ocurrió mientras «a» ya contaba");
        assertEquals(Duration.ofMinutes(25), Reportes.enNota(sesiones, "n1"));
    }

    @Test
    void horasPorDiaPartenLasSesionesQueCruzanLaMedianoche() {
        LocalDate lunes = LUN.toLocalDate();
        List<Sesion> sesiones = List.of(
                new Sesion(LocalDateTime.of(2026, 10, 19, 23, 0), LocalDateTime.of(2026, 10, 20, 1, 30), "/p", "", Sesion.Tipo.ACTIVO));
        Map<LocalDate, Duration> dias = Reportes.porDia(sesiones, "/p", lunes, lunes.plusDays(2));
        assertEquals(Duration.ofHours(1), dias.get(lunes));
        assertEquals(Duration.ofMinutes(90), dias.get(lunes.plusDays(1)));
        assertEquals(Duration.ZERO, dias.get(lunes.plusDays(2)));
        assertEquals(3, dias.size());
        assertEquals(lunes, Reportes.lunes(lunes.plusDays(4)));
        assertEquals(lunes, Reportes.lunes(lunes));
    }

    @Test
    void proyectosOrdenadosDeMasAMenos() {
        List<Sesion> sesiones = List.of(
                s(0, 30, "/p/chico", Sesion.Tipo.ACTIVO, ""),
                s(0, 120, "/p/grande", Sesion.Tipo.ACTIVO, ""),
                s(200, 260, "/p/medio", Sesion.Tipo.ACTIVO, ""));
        Map<String, Duration> r = Reportes.porProyecto(sesiones, LUN.toLocalDate(), LUN.toLocalDate());
        assertEquals(List.of("/p/grande", "/p/medio", "/p/chico"), List.copyOf(r.keySet()));
    }

    // ---------------------------------------------------------------- Entregas

    private static Nota nota(LocalDateTime entrega) {
        return Nota.nueva("Entregar informe", "", entrega, "/p", 60, LUN.minusDays(2));
    }

    @Test
    void estadoYTextoDeCadaEntrega() {
        LocalDateTime ahora = LUN;
        assertEquals(Estado.SIN_FECHA, Entregas.estado(nota(null), ahora));
        assertEquals(Estado.VENCIDA, Entregas.estado(nota(ahora.minusHours(3)), ahora));
        assertEquals(Estado.HOY, Entregas.estado(nota(ahora.plusHours(5)), ahora));
        assertEquals(Estado.PRONTA, Entregas.estado(nota(ahora.plusHours(30)), ahora));
        assertEquals(Estado.FUTURA, Entregas.estado(nota(ahora.plusDays(5)), ahora));
        assertEquals(Estado.HECHA, Entregas.estado(nota(ahora.plusHours(5)).conHecha(true), ahora));

        assertEquals("", Entregas.restante(nota(null), ahora));
        assertEquals("vence en 20 min", Entregas.restante(nota(ahora.plusMinutes(20)), ahora));
        assertEquals("vence en 3 h 20 min", Entregas.restante(nota(ahora.plusHours(3).plusMinutes(20)), ahora));
        assertEquals("vence mañana 10:00", Entregas.restante(nota(LocalDateTime.of(2026, 10, 20, 10, 0)), ahora));
        assertEquals("venció hace 15 min", Entregas.restante(nota(ahora.minusMinutes(15)), ahora));
        assertEquals("venció hace 3 h", Entregas.restante(nota(ahora.minusHours(3)), ahora));
        assertEquals("venció hace 2 días", Entregas.restante(nota(ahora.minusDays(2)), ahora));
        assertTrue(Entregas.restante(nota(ahora.plusDays(3)), ahora).startsWith("vence el "));
    }

    @Test
    void losAvisosSalenUnaVezPorUmbral() {
        Nota n = nota(LUN.plusHours(20));
        List<Entregas.Aviso> a24 = Entregas.avisos(List.of(n), LUN);
        assertEquals(1, a24.size());
        assertTrue(a24.get(0).clave().endsWith("24 h"));
        assertEquals(a24.get(0).clave(), Entregas.avisos(List.of(n), LUN.plusHours(1)).get(0).clave(), "misma clave: no se repite");
        assertTrue(Entregas.avisos(List.of(n), LUN.plusHours(18)).get(0).clave().endsWith("3 h"));
        assertTrue(Entregas.avisos(List.of(n), LUN.plusMinutes(20 * 60 - 10)).get(0).clave().endsWith("30 min"));
        List<Entregas.Aviso> vencida = Entregas.avisos(List.of(n), LUN.plusHours(21));
        assertTrue(vencida.get(0).texto().startsWith("Venció"));
        assertTrue(Entregas.avisos(List.of(n), LUN.plusDays(3)).isEmpty(), "pasado más de un día ya no se avisa");
        assertTrue(Entregas.avisos(List.of(n), LUN.minusDays(5)).isEmpty(), "falta mucho");
        assertTrue(Entregas.avisos(List.of(n.conHecha(true)), LUN.plusHours(19)).isEmpty());
        assertTrue(Entregas.avisos(List.of(nota(null)), LUN).isEmpty());
    }

    // ---------------------------------------------------------------- Almacén

    @Test
    void todoSobreviveAGuardarYCargar(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("sub/tiempo.json");
        Almacen a = new Almacen(archivo);
        Nota n = Nota.nueva("Lanzar la web", "con \"comillas\" y\nsaltos", LUN.plusDays(2), "/p/web", 90, LUN);
        a.guardarNota(n);
        a.agregar(s(0, 25, "/p/web", Sesion.Tipo.FOCO, n.id()));
        a.proyecto(new Almacen.Proyecto("/p/web", 400_000, 18_000, 20));
        a.config(new Almacen.Config(new Pomodoro.Ajustes(50, 10, 30, 3, false), 15_000, 14.5, false));
        a.guardar();

        Almacen b = Almacen.cargar(archivo);
        assertEquals(1, b.notas().size());
        assertEquals(n, b.notas().get(0));
        assertEquals("con \"comillas\" y\nsaltos", b.nota(n.id()).texto());
        assertEquals(1, b.sesiones().size());
        assertEquals(Sesion.Tipo.FOCO, b.sesiones().get(0).tipo());
        assertEquals(400_000, b.proyecto("/p/web").precio());
        assertEquals(18_000, b.tarifaDe("/p/web"));
        assertEquals(15_000, b.tarifaDe("/p/otro"), "sin tarifa propia usa la general");
        assertEquals(new Pomodoro.Ajustes(50, 10, 30, 3, false), b.config().pomodoro());
        assertEquals(14.5, b.config().retencion());
        assertFalse(b.config().sonido());
        assertEquals("web", b.proyecto("/p/web").nombre());
    }

    @Test
    void guardarNotaReemplazaPorIdYBorrarQuita() {
        Almacen a = Almacen.enMemoria();
        Nota n = nota(LUN.plusDays(1));
        a.guardarNota(n);
        a.guardarNota(n.conHecha(true));
        assertEquals(1, a.notas().size());
        assertTrue(a.nota(n.id()).hecha());
        a.borrarNota(n.id());
        assertNull(a.nota(n.id()));
        assertDoesNotThrow(a::guardar);
    }

    @Test
    void unArchivoDanadoNoTumbaNada(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("tiempo.json");
        Files.writeString(archivo, "{ esto no es json");
        assertTrue(Almacen.cargar(archivo).notas().isEmpty());
        Files.writeString(archivo, "{\"notas\":[{\"titulo\":\"\"},{\"id\":\"x\",\"titulo\":\"Buena\",\"creada\":\"2026-10-19T09:00\"},\"basura\"],"
                + "\"sesiones\":[{\"inicio\":\"nada\"}]}");
        Almacen a = Almacen.cargar(archivo);
        assertEquals(1, a.notas().size());
        assertEquals("Buena", a.notas().get(0).titulo());
        assertTrue(a.sesiones().isEmpty());
        assertNotNull(a.config());
        assertTrue(Almacen.cargar(carpeta.resolve("no-existe.json")).notas().isEmpty());
    }

    @Test
    void lasSesionesMuyViejasSeOlvidan(@TempDir Path carpeta) throws Exception {
        Almacen a = new Almacen(carpeta.resolve("t.json"));
        LocalDateTime ahora = LocalDateTime.now();
        a.agregar(new Sesion(ahora.minusDays(500), ahora.minusDays(500).plusHours(1), "/p", "", Sesion.Tipo.ACTIVO));
        a.agregar(new Sesion(ahora.minusDays(2), ahora.minusDays(2).plusHours(1), "/p", "", Sesion.Tipo.ACTIVO));
        a.guardar();
        assertEquals(1, Almacen.cargar(carpeta.resolve("t.json")).sesiones().size());
    }

    private static void assertDoesNotThrow(org.junit.jupiter.api.function.Executable e) {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(e);
    }
}
