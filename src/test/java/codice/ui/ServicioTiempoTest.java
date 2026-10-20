package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import codice.tiempo.Almacen;
import codice.tiempo.Nota;
import codice.tiempo.Pomodoro;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServicioTiempoTest {
    private Notificaciones notificaciones;
    private Almacen almacen;
    private ServicioTiempo servicio;

    @BeforeEach
    void preparar() throws Exception {
        notificaciones = new Notificaciones();
        almacen = Almacen.enMemoria();
        SwingUtilities.invokeAndWait(() -> servicio = new ServicioTiempo(almacen, notificaciones, () -> { }));
    }

    @AfterEach
    void limpiar() throws Exception {
        SwingUtilities.invokeAndWait(() -> servicio.cerrar());
    }

    @Test
    void elPomodoroSeIniciaPausaYSeDetiene() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            servicio.proyecto(Path.of("/tmp/mi-proyecto"));
            assertEquals("mi-proyecto", servicio.nombreProyecto());
            assertEquals(Pomodoro.Fase.INACTIVO, servicio.pomodoro().fase());
            servicio.alternarPomodoro();
            assertEquals(Pomodoro.Fase.FOCO, servicio.pomodoro().fase());
            assertTrue(servicio.pomodoro().corriendo());
            servicio.alternarPomodoro();
            assertFalse(servicio.pomodoro().corriendo());
            servicio.alternarPomodoro();
            assertTrue(servicio.pomodoro().corriendo());
            servicio.detener();
            assertEquals(Pomodoro.Fase.INACTIVO, servicio.pomodoro().fase());
            assertTrue(almacen.sesiones().isEmpty(), "menos de un minuto no se registra");
        });
    }

    @Test
    void saltarDeUnFocoRecienEmpezadoPasaALaPausaSinRegistrar() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            servicio.iniciarPomodoro("");
            servicio.saltar();
            assertEquals(Pomodoro.Fase.PAUSA_CORTA, servicio.pomodoro().fase());
            assertTrue(almacen.sesiones().isEmpty());
        });
    }

    @Test
    void avisaCuandoCambiaAlgo() throws Exception {
        AtomicInteger veces = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> {
            servicio.alCambiar(veces::incrementAndGet);
            servicio.alternarPomodoro();
            servicio.notaActiva("abc");
        });
        assertTrue(veces.get() >= 2);
        assertEquals("abc", servicio.notaActiva());
    }

    @Test
    void lasEntregasProximasLlegaranALasNotificaciones() throws Exception {
        Nota pronta = Nota.nueva("Entregar maqueta", "", LocalDateTime.now().plusHours(2), "", 0, LocalDateTime.now());
        almacen.guardarNota(pronta);
        Nota lejana = Nota.nueva("Algo lejano", "", LocalDateTime.now().plusDays(20), "", 0, LocalDateTime.now());
        almacen.guardarNota(lejana);
        assertEquals(pronta.id(), servicio.proximaEntrega().id());
        Thread.sleep(4600);
        SwingUtilities.invokeAndWait(() -> { });
        assertEquals(1, notificaciones.notas().size(), notificaciones.notas().toString());
        assertTrue(notificaciones.notas().get(0).texto().contains("Entregar maqueta"));
    }

    @Test
    void sinEntregasNoHayProxima() {
        assertNull(servicio.proximaEntrega());
        assertEquals(0, servicio.valorHoy());
        assertTrue(servicio.hoy().isZero());
    }

    @Test
    void laVentanaYLaFranjaSeAbrenSinFallar() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Necesita Swing con pantalla");
        SwingUtilities.invokeAndWait(() -> {
            FranjaPulso franja = new FranjaPulso(servicio, () -> { });
            assertNotNull(franja.getPreferredSize());
            VentanaTiempo.mostrar(null, servicio, 0);
            VentanaTiempo.mostrar(null, servicio, 3);
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                if (w instanceof javax.swing.JFrame f && "Tiempo".equals(f.getTitle())) {
                    assertTrue(f.isShowing());
                    f.dispose();
                }
            }
        });
    }
}
