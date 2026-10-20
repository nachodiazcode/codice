package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import codice.notas.Cuaderno;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** Las ventanas nuevas abren, y Notas siempre deja una nota elegida para que nada de lo escrito se pierda. */
class VentanasNuevasTest {
    private static JFrame ventana(String titulo) {
        for (Window w : Window.getWindows()) {
            if (w instanceof JFrame f && f.isShowing() && titulo.equals(f.getTitle())) {
                return f;
            }
        }
        return null;
    }

    private static <T> T buscar(java.awt.Container c, Class<T> tipo) {
        for (java.awt.Component h : c.getComponents()) {
            if (tipo.isInstance(h)) {
                return tipo.cast(h);
            }
            if (h instanceof java.awt.Container x) {
                T t = buscar(x, tipo);
                if (t != null) {
                    return t;
                }
            }
        }
        return null;
    }

    @Test
    void notasAbreConLaPrimeraElegidaYGuardaLoQueSeEscribe() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Necesita Swing con pantalla");
        Cuaderno c = Cuaderno.enMemoria();
        LocalDateTime t = LocalDateTime.now();
        c.guardar(c.crear(t).con("Primera", "hola", List.of(), false, t));
        SwingUtilities.invokeAndWait(() -> VentanaCuaderno.mostrar(null, c));
        SwingUtilities.invokeAndWait(() -> {
            JFrame f = ventana("Notas");
            JTextArea texto = buscar(f.getContentPane(), JTextArea.class);
            assertEquals("hola", texto.getText(), "la primera nota se abre sola");
            texto.append(" mundo");
        });
        Thread.sleep(1100);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("hola mundo", c.todos().get(0).texto(), "se guardó solo");
            ventana("Notas").dispose();
        });
    }

    @Test
    void cronometroYDesafiosAbren() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Necesita Swing con pantalla");
        SwingUtilities.invokeAndWait(() -> {
            VentanaCronometro.mostrar(null, new codice.tiempo.Cronometro(), () -> { });
            VentanaDesafios.mostrar(null, new VentanaDesafios.Anfitrion() {
                public void abrir(java.nio.file.Path archivo) { }
                public void guardarSiEstaAbierto(java.nio.file.Path archivo) { }
            }, new codice.desafios.Progreso(null));
            assertTrue(ventana("Cronómetro") != null);
            assertTrue(ventana("Desafíos") != null);
            ventana("Cronómetro").dispose();
            ventana("Desafíos").dispose();
        });
    }
}
