package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.Ajustes;
import codice.editor.Lenguaje;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EdicionDocumentoTest {
    private static final KeyStroke CMD_D = tecla(KeyEvent.VK_D, InputEvent.META_DOWN_MASK);
    private Documento documento;

    @BeforeEach
    void preparar() throws Exception {
        edt(() -> {
            Ajustes ajustes = new Ajustes();
            ajustes.suspender();
            documento = new Documento(new Documento.Oyente() {
                @Override
                public void documentoEditado(Documento documento) {
                }

                @Override
                public void cursorMovido(Documento documento) {
                }
            }, ajustes);
        });
    }

    @AfterEach
    void limpiar() throws Exception {
        edt(() -> documento.cerrar());
    }

    @Test
    void cmdYCtrlDeshacenYRehacenSinRecursion() throws Exception {
        edt(() -> {
            Map<KeyStroke, Runnable> teclas = new LinkedHashMap<>();
            for (int modificador : new int[] {InputEvent.META_DOWN_MASK, InputEvent.CTRL_DOWN_MASK}) {
                teclas.put(tecla(KeyEvent.VK_Z, modificador), documento::deshacer);
                teclas.put(tecla(KeyEvent.VK_Z, modificador | InputEvent.SHIFT_DOWN_MASK), documento::rehacer);
            }
            KeyStroke ctrlY = tecla(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK);
            teclas.put(ctrlY, documento::rehacer);
            documento.instalarAtajos(teclas, teclas.keySet());
            cargar("base");
            documento.area.append(" editada");

            pulsar(tecla(KeyEvent.VK_Z, InputEvent.META_DOWN_MASK));
            assertEquals("base", documento.area.getText());
            pulsar(tecla(KeyEvent.VK_Z, InputEvent.META_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
            assertEquals("base editada", documento.area.getText());
            pulsar(tecla(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK));
            assertEquals("base", documento.area.getText());
            pulsar(tecla(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
            assertEquals("base editada", documento.area.getText());
            pulsar(tecla(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK));
            pulsar(ctrlY);
            assertEquals("base editada", documento.area.getText());
        });
    }

    @Test
    void comentarVariasLineasSeDeshaceEnUnaSolaAccion() throws Exception {
        edt(() -> {
            String original = "uno();\n  dos();\ntres();";
            cargar(original);
            documento.area.select(0, "uno();\n  dos();\n".length());
            documento.alternarComentario();
            String comentado = "// uno();\n  // dos();\ntres();";
            assertEquals(comentado, documento.area.getText());
            documento.deshacer();
            assertEquals(original, documento.area.getText());
            assertFalse(documento.area.canUndo());
            documento.rehacer();
            assertEquals(comentado, documento.area.getText());
        });
    }

    @Test
    void duplicarUnaSeleccionMultilineaConservaElRestoYSeDeshaceCompleta() throws Exception {
        edt(() -> {
            String original = "uno\ndos\ntres\n";
            cargar(original);
            documento.area.select(0, "uno\ndos\n".length());
            documento.duplicarLinea();
            assertEquals("uno\ndos\nuno\ndos\ntres\n", documento.area.getText());
            documento.deshacer();
            assertEquals(original, documento.area.getText());
            assertFalse(documento.area.canUndo());
        });
    }

    @Test
    void duplicarLaUltimaLineaSinSaltoFinalAgregaUnaLineaCompleta() throws Exception {
        edt(() -> {
            String original = "primera\nultima";
            cargar(original);
            documento.area.setCaretPosition(original.length());
            documento.duplicarLinea();
            assertEquals("primera\nultima\nultima", documento.area.getText());
            documento.deshacer();
            assertEquals(original, documento.area.getText());
            assertFalse(documento.area.canUndo());
        });
    }

    @Test
    void laSangriaUsaElAnchoElegidoYSeDeshaceComoUnSoloCambio() throws Exception {
        edt(() -> {
            String original = "uno\ndos\n";
            cargar(original);
            documento.fijarEspacios(2);
            documento.area.selectAll();
            documento.sangrar(true);
            assertEquals("  uno\n  dos\n", documento.area.getText());
            documento.deshacer();
            assertEquals(original, documento.area.getText());
            assertFalse(documento.area.canUndo());
            documento.rehacer();
            documento.area.selectAll();
            documento.sangrar(false);
            assertEquals(original, documento.area.getText());
        });
    }

    @Test
    void desactivarOReasignarUnAtajoReservadoNuncaRevelaSuAccionNativa() throws Exception {
        edt(() -> {
            AtomicInteger nativa = new AtomicInteger();
            documento.area.getInputMap().put(CMD_D, "prueba.borrado-nativo");
            documento.area.getActionMap().put("prueba.borrado-nativo", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    nativa.incrementAndGet();
                    documento.area.setText("");
                }
            });
            String original = "valor\notro";
            cargar(original);
            documento.instalarAtajos(Map.of(CMD_D, documento::seleccionarSiguiente), Set.of(CMD_D));
            pulsar(CMD_D);
            assertEquals("valor", documento.area.getSelectedText());

            documento.instalarAtajos(Map.of(), Set.of(CMD_D));
            documento.area.setCaretPosition(0);
            pulsar(CMD_D);
            assertEquals(original, documento.area.getText());
            assertNull(documento.area.getSelectedText());

            KeyStroke otra = tecla(KeyEvent.VK_K, InputEvent.META_DOWN_MASK);
            documento.instalarAtajos(Map.of(otra, documento::seleccionarSiguiente), Set.of(CMD_D, otra));
            pulsar(CMD_D);
            assertEquals(original, documento.area.getText());
            pulsar(otra);
            assertEquals("valor", documento.area.getSelectedText());
            assertEquals(0, nativa.get());
        });
    }

    @Test
    void reinstalarRestauraElAtajoPrevioYNoAcumulaAcciones() throws Exception {
        edt(() -> {
            KeyStroke propia = tecla(KeyEvent.VK_F6, 0);
            AtomicInteger anteriores = new AtomicInteger();
            AtomicInteger nuevas = new AtomicInteger();
            Action anterior = new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    anteriores.incrementAndGet();
                }
            };
            documento.area.getInputMap().put(propia, "prueba.accion-previa");
            documento.area.getActionMap().put("prueba.accion-previa", anterior);
            Set<Object> iniciales = clavesDeAcciones();
            documento.instalarAtajos(Map.of(propia, nuevas::incrementAndGet), Set.of(CMD_D));
            pulsar(propia);
            assertEquals(1, nuevas.get());
            assertEquals(0, anteriores.get());
            int limite = clavesDeAcciones().size();

            for (int i = 0; i < 20; i++) {
                Map<KeyStroke, Runnable> teclas = i % 2 == 0 ? Map.of() : Map.of(propia, nuevas::incrementAndGet);
                documento.instalarAtajos(teclas, Set.of(CMD_D));
                assertTrue(clavesDeAcciones().size() <= limite);
            }
            documento.instalarAtajos(Map.of(), Set.of());
            assertEquals("prueba.accion-previa", documento.area.getInputMap().get(propia));
            assertSame(anterior, documento.area.getActionMap().get("prueba.accion-previa"));
            assertEquals(iniciales, clavesDeAcciones());
            pulsar(propia);
            assertEquals(1, anteriores.get());
        });
    }

    private void cargar(String texto) {
        documento.cargar(texto, "\n", "UTF-8", Lenguaje.JAVA, null);
    }

    private Set<Object> clavesDeAcciones() {
        Object[] claves = documento.area.getActionMap().keys();
        return claves == null ? Set.of() : Arrays.stream(claves).collect(Collectors.toSet());
    }

    private void pulsar(KeyStroke tecla) {
        Object clave = documento.area.getInputMap().get(tecla);
        assertNotNull(clave, tecla.toString());
        Action accion = documento.area.getActionMap().get(clave);
        assertNotNull(accion, clave.toString());
        accion.actionPerformed(new ActionEvent(documento.area, ActionEvent.ACTION_PERFORMED, clave.toString()));
    }

    private static KeyStroke tecla(int codigo, int modificadores) {
        return KeyStroke.getKeyStroke(codigo, modificadores);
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
            if (e.getCause() instanceof Exception excepcion) {
                throw excepcion;
            }
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw new AssertionError(e.getCause());
        }
    }

    @FunctionalInterface
    private interface Trabajo {
        void ejecutar() throws Exception;
    }
}
