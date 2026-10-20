package codice.ui;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import codice.Ajustes;
import codice.editor.Lenguaje;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.prefs.AbstractPreferences;
import javax.swing.Action;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import org.fife.ui.autocomplete.AutoCompletion;
import org.fife.ui.autocomplete.Completion;
import org.fife.ui.autocomplete.DefaultCompletionProvider;
import org.fife.ui.autocomplete.TemplateCompletion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SugeridorTest {
    private Documento documento;
    private Sugeridor sugeridor;
    private AutoCompletion completador;
    private DefaultCompletionProvider proveedor;
    private PreferenciasMemoria preferencias;
    private JFrame ventana;

    @BeforeEach
    void preparar() throws Exception {
        edt(() -> {
            Ajustes ajustes = new Ajustes();
            ajustes.suspender();
            preferencias = new PreferenciasMemoria();
            preferencias.putBoolean("autocompletar", true);
            preferencias.put("modoSugerencia", "codice");
            Field campoPreferencias = Ajustes.class.getDeclaredField("prefs");
            campoPreferencias.setAccessible(true);
            campoPreferencias.set(ajustes, preferencias);
            documento = new Documento(new Documento.Oyente() {
                @Override
                public void documentoEditado(Documento documento) {
                }

                @Override
                public void cursorMovido(Documento documento) {
                }
            }, ajustes);
            sugeridor = (Sugeridor) campo(documento, "sugeridor");
            completador = sugeridor.completador;
            proveedor = sugeridor.proveedor;
        });
    }

    @AfterEach
    void limpiar() throws Exception {
        edt(() -> {
            if (sugeridor != null) {
                cerrar();
            }
            if (ventana != null) {
                ventana.dispose();
            }
        });
    }

    @Test
    void ofreceFragmentosDelLenguajeInclusoConElDisparadorCompleto() throws Exception {
        edt(() -> {
            cargar(Lenguaje.PYTHON, "for");
            assertTrue(opciones().stream().anyMatch(c -> c instanceof TemplateCompletion
                    && "for".equals(c.getInputText())));
            assertFalse(opciones().stream().anyMatch(c -> "fori".equals(c.getInputText())));

            cargar(Lenguaje.JAVA, "for");
            assertTrue(opciones().stream().anyMatch(c -> c instanceof TemplateCompletion
                    && "fori".equals(c.getInputText())));
            assertFalse(opciones().stream().anyMatch(c -> c instanceof TemplateCompletion
                    && "for".equals(c.getInputText())));
        });
    }

    @Test
    void reconocePrefijosUnicodeYNoOfreceCompletarEnMedioDeUnaPalabra() throws Exception {
        edt(() -> {
            cargar(Lenguaje.JAVASCRIPT, "objeto.acci\u00f3n");
            assertEquals("acci\u00f3n", proveedor.getAlreadyEnteredText(documento.area));
            cargar(Lenguaje.PYTHON, "ni\u00f1");
            assertEquals("ni\u00f1", proveedor.getAlreadyEnteredText(documento.area));
            cargar(Lenguaje.PYTHON, "print");
            documento.area.setCaretPosition(2);
            assertTrue(opciones().isEmpty());
        });
    }

    @Test
    void unaSeleccionActivaNoSeReemplazaConUnaSugerenciaPrevia() throws Exception {
        edt(() -> {
            cargar(Lenguaje.PYTHON, "pr");
            Completion previa = opciones().stream().filter(c -> "print".equals(c.getInputText()))
                    .findFirst().orElseThrow();
            cargar(Lenguaje.PYTHON, "texto protegido");
            documento.area.select(0, 5);
            assertTrue(opciones().isEmpty());
            insertar(previa);
            assertEquals("texto protegido", documento.area.getText());
            assertEquals("texto", documento.area.getSelectedText());
        });
    }

    @Test
    void elFragmentoRespetaLaSangriaYSeleccionaElPrimerCampo() throws Exception {
        mostrar();
        edt(() -> {
            cargar(Lenguaje.PYTHON, "if listo:\n    for");
            insertar(fragmento("for"));
            assertEquals("if listo:\n    for elemento in elementos:\n        ", documento.area.getText());
            assertEquals("elemento", documento.area.getSelectedText());
            assertFalse(documento.area.getText().contains("\t"));
        });
    }

    @Test
    void elCatalogoInsertaEnElCursorSinBorrarLaPalabraAnterior() throws Exception {
        mostrar();
        edt(() -> {
            cargar(Lenguaje.JAVA, "return valor;");
            documento.area.setCaretPosition(documento.area.getText().length() - 1);
            Field catalogo = Sugeridor.class.getDeclaredField("catalogo");
            catalogo.setAccessible(true);
            catalogo.setBoolean(sugeridor, true);
            insertar(fragmento("sout"));
            assertEquals("return valorSystem.out.println(valor);;", documento.area.getText());
            assertEquals("valor", documento.area.getSelectedText());
        });
    }

    @Test
    void tabYShiftTabRecorrenCamposYLasReferenciasSeActualizan() throws Exception {
        mostrar();
        edt(() -> {
            cargar(Lenguaje.JAVA, "fori");
            insertar(fragmento("fori"));
            assertEquals("i", documento.area.getSelectedText());
            documento.area.replaceSelection("indice");
            assertEquals("ParamCompKey.Tab", documento.area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
        });
        // Las copias se sincronizan con invokeLater al terminar la edición del campo.
        edt(() -> {
            assertEquals("ParamCompKey.Tab", documento.area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0)));
            assertEquals("for (int indice = 0; indice < limite; indice++) {\n    \n}", documento.area.getText());
            pulsar(KeyEvent.VK_TAB, 0);
            assertEquals("limite", documento.area.getSelectedText());
            pulsar(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK);
            assertEquals("indice", documento.area.getSelectedText());
            pulsar(KeyEvent.VK_TAB, 0);
            assertEquals("limite", documento.area.getSelectedText());
            pulsar(KeyEvent.VK_TAB, 0);
            assertNull(documento.area.getSelectedText());
            assertEquals(documento.area.getText().indexOf("\n    \n") + 5, documento.area.getCaretPosition());
        });
    }

    @Test
    void unSoloDeshacerRevierteTodaLaExpansion() throws Exception {
        mostrar();
        edt(() -> {
            cargar(Lenguaje.HTML, "html5");
            insertar(fragmento("html5"));
            assertTrue(documento.area.getText().startsWith("<!DOCTYPE html>"));
            documento.area.undoLastAction();
            assertEquals("html5", documento.area.getText());
            assertFalse(documento.area.canUndo());
        });
    }

    @Test
    void desactivarElAutocompletadoImpideOfrecerEInsertarSugerencias() throws Exception {
        edt(() -> {
            cargar(Lenguaje.PYTHON, "for");
            Completion previa = fragmento("for");
            preferencias.putBoolean("autocompletar", false);
            assertTrue(opciones().isEmpty());
            insertar(previa);
            documento.sugerir();
            assertEquals("for", documento.area.getText());
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void ocultarCancelaTodasLasTareasAunqueDoneLasRetireDeLaLista() throws Exception {
        edt(() -> {
            List<SwingWorker<?, ?>> tareas = (List<SwingWorker<?, ?>>) campo(sugeridor, "tareas");
            for (int i = 0; i < 2; i++) {
                tareas.add(new SwingWorker<Void, Void>() {
                    @Override
                    protected Void doInBackground() {
                        return null;
                    }

                    @Override
                    protected void done() {
                        tareas.remove(this);
                    }
                });
            }
            List<SwingWorker<?, ?>> pendientes = List.copyOf(tareas);
            assertDoesNotThrow(sugeridor::ocultar);
            assertTrue(tareas.isEmpty());
            assertTrue(pendientes.stream().allMatch(SwingWorker::isCancelled));
        });
    }

    @Test
    void cerrarCancelaLosCamposYDesinstalaElCompletador() throws Exception {
        mostrar();
        edt(() -> {
            cargar(Lenguaje.JAVA, "fori");
            KeyStroke tab = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0);
            Object accionAnterior = documento.area.getInputMap().get(tab);
            insertar(fragmento("fori"));
            assertFalse(accionAnterior.equals(documento.area.getInputMap().get(tab)));
            cerrar();
            assertNull(completador.getTextComponent());
            assertEquals(accionAnterior, documento.area.getInputMap().get(tab));
            assertTrue(opciones().isEmpty());
        });
    }

    private void cargar(Lenguaje lenguaje, String texto) {
        documento.cargar(texto, "\n", "UTF-8", lenguaje, null);
        documento.area.setCaretPosition(texto.length());
    }

    private List<Completion> opciones() {
        return proveedor.getCompletions(documento.area);
    }

    private Completion fragmento(String disparador) {
        return opciones().stream().filter(c -> c instanceof TemplateCompletion
                && disparador.equals(c.getInputText())).findFirst().orElseThrow();
    }

    private void insertar(Completion completion) {
        sugeridor.completador.insertCompletion(completion, false);
    }

    private void cerrar() {
        sugeridor.cerrar();
    }

    private void mostrar() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "La inserci\u00f3n de plantillas necesita Swing con pantalla");
        edt(() -> {
            ventana = new JFrame("Prueba de fragmentos de C\u00f3dice");
            ventana.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            ventana.setFocusableWindowState(false);
            ventana.setAutoRequestFocus(false);
            ventana.setContentPane(documento.panel);
            ventana.setSize(640, 400);
            ventana.setVisible(true);
            ventana.validate();
        });
        // Procesa los eventos de tama\u00f1o y jerarqu\u00eda antes de abrir el contexto de campos.
        edt(() -> { });
    }

    private void pulsar(int codigo, int modificadores) {
        Object clave = documento.area.getInputMap().get(KeyStroke.getKeyStroke(codigo, modificadores));
        assertNotNull(clave);
        Action accion = documento.area.getActionMap().get(clave);
        assertNotNull(accion);
        accion.actionPerformed(new ActionEvent(documento.area, ActionEvent.ACTION_PERFORMED, clave.toString()));
    }

    private static Object campo(Object objeto, String nombre) throws Exception {
        Field campo = objeto.getClass().getDeclaredField(nombre);
        campo.setAccessible(true);
        return campo.get(objeto);
    }

    private static void edt(Trabajo trabajo) throws Exception {
        FutureTask<Void> tarea = new FutureTask<>(() -> {
            trabajo.ejecutar();
            return null;
        });
        SwingUtilities.invokeAndWait(tarea);
        try {
            tarea.get();
        } catch (ExecutionException e) {
            propagar(e.getCause());
        }
    }

    private static void propagar(Throwable causa) throws Exception {
        if (causa instanceof Exception excepcion) {
            throw excepcion;
        }
        if (causa instanceof Error error) {
            throw error;
        }
        throw new AssertionError(causa);
    }

    @FunctionalInterface
    private interface Trabajo {
        void ejecutar() throws Exception;
    }

    /** Un nodo privado para que ninguna prueba lea o escriba ajustes del usuario. */
    private static final class PreferenciasMemoria extends AbstractPreferences {
        private final Map<String, String> valores = new HashMap<>();

        PreferenciasMemoria() {
            super(null, "");
        }

        @Override
        protected void putSpi(String clave, String valor) {
            valores.put(clave, valor);
        }

        @Override
        protected String getSpi(String clave) {
            return valores.get(clave);
        }

        @Override
        protected void removeSpi(String clave) {
            valores.remove(clave);
        }

        @Override
        protected void removeNodeSpi() {
            valores.clear();
        }

        @Override
        protected String[] keysSpi() {
            return valores.keySet().toArray(String[]::new);
        }

        @Override
        protected String[] childrenNamesSpi() {
            return new String[0];
        }

        @Override
        protected AbstractPreferences childSpi(String nombre) {
            throw new UnsupportedOperationException(nombre);
        }

        @Override
        protected void syncSpi() {
        }

        @Override
        protected void flushSpi() {
        }
    }
}
