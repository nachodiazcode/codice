package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Locale;
import javax.swing.Action;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.AbstractDocument;
import javax.swing.text.PlainDocument;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.jupiter.api.Test;

class EdicionTextoTest {
    @Test
    void elHistorialYLosAtajosPertenecenAlCampoEditado() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextField primero = new JTextField();
            JTextField segundo = new JTextField();
            EdicionTexto.instalar(primero);
            EdicionTexto.instalar(segundo);
            primero.replaceSelection("consulta");
            segundo.replaceSelection("reemplazo");

            assertTrue(EdicionTexto.puedeDeshacer(primero));
            pulsar(primero, KeyEvent.VK_Z, menu());
            assertEquals("", primero.getText());
            assertEquals("reemplazo", segundo.getText());
            assertFalse(EdicionTexto.puedeDeshacer(primero));
            assertTrue(EdicionTexto.puedeRehacer(primero));
            pulsar(primero, KeyEvent.VK_Z, menu() | InputEvent.SHIFT_DOWN_MASK);
            assertEquals("consulta", primero.getText());
            assertFalse(EdicionTexto.puedeRehacer(primero));

            if (menu() == InputEvent.CTRL_DOWN_MASK) {
                EdicionTexto.deshacer(primero);
                pulsar(primero, KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK);
                assertEquals("consulta", primero.getText());
            }
        });
    }

    @Test
    void volverAInstalarNoDuplicaOyentesNiReiniciaElHistorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea campo = new JTextArea();
            AbstractDocument documento = (AbstractDocument) campo.getDocument();
            int anteriores = documento.getUndoableEditListeners().length;
            EdicionTexto.instalar(campo);
            campo.replaceSelection("texto");
            EdicionTexto.instalar(campo);
            EdicionTexto.instalar(campo);
            assertEquals(anteriores + 1, documento.getUndoableEditListeners().length);
            EdicionTexto.deshacer(campo);
            assertEquals("", campo.getText());
            assertFalse(EdicionTexto.puedeDeshacer(campo));
            EdicionTexto.rehacer(campo);
            assertEquals("texto", campo.getText());
        });
    }

    @Test
    void cambiarElDocumentoRetiraElOyenteAnteriorYEmpiezaOtroHistorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextField campo = new JTextField();
            AbstractDocument anterior = (AbstractDocument) campo.getDocument();
            int oyentesAnteriores = anterior.getUndoableEditListeners().length;
            EdicionTexto.instalar(campo);
            campo.replaceSelection("anterior");
            PlainDocument nuevo = new PlainDocument();
            campo.setDocument(nuevo);

            // Consultar o ejecutar la acción también detecta cambios antes del siguiente foco.
            assertFalse(EdicionTexto.puedeDeshacer(campo));
            assertEquals(oyentesAnteriores, anterior.getUndoableEditListeners().length);
            assertEquals(1, nuevo.getUndoableEditListeners().length);
            campo.replaceSelection("nuevo");
            EdicionTexto.deshacer(campo);
            assertEquals("", campo.getText());
            EdicionTexto.rehacer(campo);
            assertEquals("nuevo", campo.getText());
        });
    }

    @Test
    void elEditorDeCodigoConservaSuGestorNativoYSusEdicionesAtomicas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            RSyntaxTextArea campo = new RSyntaxTextArea();
            AbstractDocument documento = (AbstractDocument) campo.getDocument();
            int anteriores = documento.getUndoableEditListeners().length;
            EdicionTexto.instalar(campo);
            assertEquals(anteriores, documento.getUndoableEditListeners().length);
            campo.beginAtomicEdit();
            try {
                campo.append("una\n");
                campo.append("otra\n");
            } finally {
                campo.endAtomicEdit();
            }
            EdicionTexto.deshacer(campo);
            assertEquals("", campo.getText());
            assertFalse(EdicionTexto.puedeDeshacer(campo));
            EdicionTexto.rehacer(campo);
            assertEquals("una\notra\n", campo.getText());
        });
    }

    @Test
    void lasContrasenasYLaSalidaDeSoloLecturaNoAcumulanHistorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPasswordField clave = new JPasswordField();
            JTextArea salida = new JTextArea();
            salida.setEditable(false);
            for (var campo : java.util.List.of(clave, salida)) {
                AbstractDocument documento = (AbstractDocument) campo.getDocument();
                int anteriores = documento.getUndoableEditListeners().length;
                Object teclaAnterior = campo.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu()));
                EdicionTexto.instalar(campo);
                campo.setText("contenido");
                EdicionTexto.deshacer(campo);
                assertFalse(EdicionTexto.puedeDeshacer(campo));
                assertFalse(EdicionTexto.puedeRehacer(campo));
                assertEquals(anteriores, documento.getUndoableEditListeners().length);
                assertEquals(teclaAnterior, campo.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu())));
            }
        });
    }

    @Test
    void unCampoConvertidoEnSalidaRestauraLosAtajosYDescartaSuHistorial() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTextArea campo = new JTextArea();
            KeyStroke tecla = KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu());
            campo.getInputMap().put(tecla, "accion-anterior");
            AbstractDocument documento = (AbstractDocument) campo.getDocument();
            int anteriores = documento.getUndoableEditListeners().length;
            EdicionTexto.instalar(campo);
            campo.replaceSelection("editable");
            campo.setEditable(false);
            campo.append(" salida");
            EdicionTexto.instalar(campo);
            assertEquals("accion-anterior", campo.getInputMap().get(tecla));
            assertEquals(anteriores, documento.getUndoableEditListeners().length);
            assertFalse(EdicionTexto.puedeDeshacer(campo));
            campo.setEditable(true);
            EdicionTexto.instalar(campo);
            assertFalse(EdicionTexto.puedeDeshacer(campo));
            campo.append(" nueva");
            EdicionTexto.deshacer(campo);
            assertEquals("editable salida", campo.getText());
        });
    }

    @Test
    void lasAccionesSinCampoONoDisponiblesSonInofensivas() {
        EdicionTexto.instalar(null);
        EdicionTexto.deshacer(null);
        EdicionTexto.rehacer(null);
        assertFalse(EdicionTexto.puedeDeshacer(null));
        assertFalse(EdicionTexto.puedeRehacer(null));
    }

    private static int menu() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")
                ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
    }

    private static void pulsar(JTextField campo, int codigo, int modificadores) {
        Object clave = campo.getInputMap().get(KeyStroke.getKeyStroke(codigo, modificadores));
        assertNotNull(clave);
        Action accion = campo.getActionMap().get(clave);
        assertNotNull(accion);
        accion.actionPerformed(new ActionEvent(campo, ActionEvent.ACTION_PERFORMED, clave.toString()));
    }
}
