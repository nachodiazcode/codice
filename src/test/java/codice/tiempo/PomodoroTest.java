package codice.tiempo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.tiempo.Pomodoro.Ajustes;
import codice.tiempo.Pomodoro.Evento;
import codice.tiempo.Pomodoro.Fase;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PomodoroTest {
    private static final Instant T0 = Instant.parse("2026-10-19T09:00:00Z");

    private static Instant en(long minutos) {
        return T0.plus(Duration.ofMinutes(minutos));
    }

    @Test
    void unFocoCorreYSeCierraSolo() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        assertEquals(Fase.INACTIVO, p.fase());
        assertNull(p.tick(en(1)));
        p.iniciar(T0);
        assertEquals(Fase.FOCO, p.fase());
        assertTrue(p.corriendo());
        assertEquals(Duration.ofMinutes(25), p.restante(T0));
        assertEquals(Duration.ofMinutes(10), p.restante(en(15)));
        assertNull(p.tick(en(24)));
        Evento e = p.tick(en(25));
        assertNotNull(e);
        assertEquals(Fase.FOCO, e.terminada());
        assertEquals(Fase.PAUSA_CORTA, e.siguiente());
        assertEquals(Duration.ofMinutes(25), e.duracion());
        assertTrue(e.completa());
        assertEquals(1, p.focosCompletados());
        assertEquals(Fase.PAUSA_CORTA, p.fase());
        assertTrue(p.corriendo(), "la pausa arranca sola");
        assertEquals(Duration.ofMinutes(5), p.restante(en(25)));
    }

    @Test
    void cadaCuartoFocoTocaPausaLarga() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        p.iniciar(T0);
        long t = 0;
        for (int foco = 1; foco <= 4; foco++) {
            t += 25;
            Evento e = p.tick(en(t));
            assertEquals(Fase.FOCO, e.terminada());
            assertEquals(foco == 4 ? Fase.PAUSA_LARGA : Fase.PAUSA_CORTA, e.siguiente(), "foco " + foco);
            t += foco == 4 ? 15 : 5;
            Evento pausa = p.tick(en(t));
            assertEquals(Fase.FOCO, pausa.siguiente());
        }
        assertEquals(4, p.focosCompletados());
        assertEquals(Fase.FOCO, p.fase());
        assertEquals(1, p.focoActual(), "vuelve a empezar la tanda");
    }

    @Test
    void pausarYReanudarNoCuentaLoQueNoSeTrabajo() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        p.iniciar(T0);
        p.pausar(en(10));
        assertFalse(p.corriendo());
        assertEquals(Duration.ofMinutes(10), p.transcurrido(en(50)));
        assertNull(p.tick(en(60)), "en pausa no avanza");
        p.reanudar(en(60));
        assertEquals(Duration.ofMinutes(15), p.restante(en(60)));
        assertNull(p.tick(en(74)));
        assertNotNull(p.tick(en(75)));
    }

    @Test
    void saltarUnFocoGuardaLoTrabajadoPeroNoCuentaComoCompleto() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        p.iniciar(T0);
        Evento e = p.saltar(en(12));
        assertEquals(Fase.FOCO, e.terminada());
        assertEquals(Duration.ofMinutes(12), e.duracion());
        assertFalse(e.completa());
        assertEquals(0, p.focosCompletados());
        assertEquals(Fase.PAUSA_CORTA, p.fase());
    }

    @Test
    void detenerDevuelveLoTrabajadoYDejaTodoQuieto() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        assertNull(p.detener(T0));
        p.iniciar(T0);
        Evento e = p.detener(en(7));
        assertEquals(Duration.ofMinutes(7), e.duracion());
        assertEquals(Fase.INACTIVO, p.fase());
        assertFalse(p.corriendo());
        assertNull(p.tick(en(100)));
        p.iniciar(en(100));
        assertEquals(Duration.ofMinutes(25), p.restante(en(100)), "el siguiente foco parte de cero");
    }

    @Test
    void sinAutoSiguienteLaFaseNuevaEsperaAQueLaInicien() {
        Pomodoro p = new Pomodoro(new Ajustes(25, 5, 15, 4, false));
        p.iniciar(T0);
        Evento e = p.tick(en(25));
        assertEquals(Fase.PAUSA_CORTA, e.siguiente());
        assertFalse(p.corriendo());
        assertNull(p.tick(en(40)));
        p.iniciar(en(40));
        assertTrue(p.corriendo());
        assertNotNull(p.tick(en(45)));
    }

    @Test
    void siSeDurmioLaComputadoraLaFaseSeCierraUnaSolaVez() {
        Pomodoro p = new Pomodoro(Ajustes.ESTANDAR);
        p.iniciar(T0);
        Evento e = p.tick(en(600));
        assertEquals(Duration.ofMinutes(25), e.duracion(), "solo cuenta lo planeado, no las horas dormida");
        assertEquals(Fase.PAUSA_CORTA, p.fase());
        assertEquals(Duration.ofMinutes(5), p.restante(en(600)));
    }

    @Test
    void losAjustesSeLimitanAValoresRazonables() {
        Ajustes a = new Ajustes(0, 999, -4, 1, true);
        assertEquals(1, a.focoMin());
        assertEquals(60, a.cortaMin());
        assertEquals(1, a.largaMin());
        assertEquals(2, a.cadaCiclos());
        Pomodoro p = new Pomodoro(null);
        assertEquals(Ajustes.ESTANDAR, p.ajustes());
    }
}
