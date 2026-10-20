package codice.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import codice.Ajustes;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** La ventana completa debe poder construirse: un orden equivocado en el constructor la deja sin abrir. */
class VentanaArranqueTest {
    @Test
    void laVentanaPrincipalSeConstruyeYSeMuestra() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Necesita Swing con pantalla");
        SwingUtilities.invokeAndWait(() -> {
            Ajustes ajustes = new Ajustes();
            ajustes.suspender();
            Ventana ventana = new Ventana(ajustes);
            ventana.mostrar();
            boolean hay = false;
            for (Window w : Window.getWindows()) {
                if (w instanceof JFrame f && f.isShowing() && "Códice".equals(f.getTitle())) {
                    hay = true;
                    f.dispose();
                }
            }
            assertTrue(hay, "debe verse la ventana de Códice");
        });
    }
}
