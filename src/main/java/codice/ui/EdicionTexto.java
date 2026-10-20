package codice.ui;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.InputMap;
import javax.swing.JPasswordField;
import javax.swing.KeyStroke;
import javax.swing.event.UndoableEditListener;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

/** Edición local al control que tiene el foco, sin reenviar sus propios atajos. */
final class EdicionTexto {
    private static final String HISTORIAL = "codice.edicionTexto.historial";
    private static final String DESHACER = "codice.edicionTexto.deshacer";
    private static final String REHACER = "codice.edicionTexto.rehacer";

    private EdicionTexto() {
    }

    /** Se llama al enfocar un campo; repetirlo no duplica el historial ni sus oyentes. */
    static void instalar(JTextComponent componente) {
        if (componente == null || componente instanceof RSyntaxTextArea) {
            return;
        }
        Historial historial = (Historial) componente.getClientProperty(HISTORIAL);
        if (!editable(componente)) {
            if (historial != null) {
                historial.desconectar();
                historial.restaurarTeclas();
                componente.putClientProperty(HISTORIAL, null);
            }
            return;
        }
        if (historial == null) {
            historial = new Historial(componente);
            componente.putClientProperty(HISTORIAL, historial);
            historial.instalarTeclas();
        }
        historial.conectar(componente.getDocument());
    }

    static void deshacer(JTextComponent componente) {
        if (!puedeDeshacer(componente)) {
            return;
        }
        if (componente instanceof RSyntaxTextArea area) {
            area.undoLastAction();
        } else {
            try {
                historial(componente).gestor.undo();
            } catch (CannotUndoException ignored) {
                // El documento cambió después de comprobar su historial.
            }
        }
    }

    static void rehacer(JTextComponent componente) {
        if (!puedeRehacer(componente)) {
            return;
        }
        if (componente instanceof RSyntaxTextArea area) {
            area.redoLastAction();
        } else {
            try {
                historial(componente).gestor.redo();
            } catch (CannotRedoException ignored) {
                // El documento cambió después de comprobar su historial.
            }
        }
    }

    static boolean puedeDeshacer(JTextComponent componente) {
        instalar(componente);
        if (!editable(componente)) {
            return false;
        }
        return componente instanceof RSyntaxTextArea area ? area.canUndo() : historial(componente).gestor.canUndo();
    }

    static boolean puedeRehacer(JTextComponent componente) {
        instalar(componente);
        if (!editable(componente)) {
            return false;
        }
        return componente instanceof RSyntaxTextArea area ? area.canRedo() : historial(componente).gestor.canRedo();
    }

    private static boolean editable(JTextComponent componente) {
        return componente != null && componente.isEditable() && componente.isEnabled()
                && !(componente instanceof JPasswordField);
    }

    private static Historial historial(JTextComponent componente) {
        return (Historial) componente.getClientProperty(HISTORIAL);
    }

    private static boolean tieneClaveLocal(InputMap mapa, KeyStroke tecla) {
        KeyStroke[] claves = mapa.keys();
        return claves != null && Arrays.asList(claves).contains(tecla);
    }

    private record Vinculo(boolean local, Object anterior, String instalado) {
    }

    private static final class Historial {
        private final JTextComponent componente;
        private final UndoManager gestor = new UndoManager();
        private final UndoableEditListener oyente;
        private final Map<KeyStroke, Vinculo> teclas = new LinkedHashMap<>();
        private final Action deshacer;
        private final Action rehacer;
        private Action deshacerAnterior;
        private Action rehacerAnterior;
        private Document documento;

        Historial(JTextComponent componente) {
            this.componente = componente;
            oyente = evento -> {
                if (editable(componente) && componente.getDocument() == documento) {
                    gestor.undoableEditHappened(evento);
                } else {
                    // Un campo convertido en salida no debe acumular texto para deshacer.
                    gestor.discardAllEdits();
                }
            };
            deshacer = new AbstractAction("Deshacer") {
                @Override
                public void actionPerformed(ActionEvent evento) {
                    EdicionTexto.deshacer(componente);
                }
            };
            rehacer = new AbstractAction("Rehacer") {
                @Override
                public void actionPerformed(ActionEvent evento) {
                    EdicionTexto.rehacer(componente);
                }
            };
        }

        void conectar(Document nuevo) {
            if (documento == nuevo) {
                return;
            }
            desconectar();
            documento = nuevo;
            documento.addUndoableEditListener(oyente);
        }

        void desconectar() {
            if (documento != null) {
                documento.removeUndoableEditListener(oyente);
                documento = null;
            }
            gestor.discardAllEdits();
        }

        void instalarTeclas() {
            boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
            int menu = mac ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
            poner(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu), DESHACER);
            poner(KeyStroke.getKeyStroke(KeyEvent.VK_Z, menu | InputEvent.SHIFT_DOWN_MASK), REHACER);
            if (!mac) {
                poner(KeyStroke.getKeyStroke(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK), REHACER);
            }
            deshacerAnterior = componente.getActionMap().get(DESHACER);
            rehacerAnterior = componente.getActionMap().get(REHACER);
            componente.getActionMap().put(DESHACER, deshacer);
            componente.getActionMap().put(REHACER, rehacer);
        }

        private void poner(KeyStroke tecla, String accion) {
            InputMap mapa = componente.getInputMap();
            teclas.put(tecla, new Vinculo(tieneClaveLocal(mapa, tecla), mapa.get(tecla), accion));
            mapa.put(tecla, accion);
        }

        void restaurarTeclas() {
            InputMap mapa = componente.getInputMap();
            for (Map.Entry<KeyStroke, Vinculo> entrada : teclas.entrySet()) {
                Vinculo vinculo = entrada.getValue();
                if (vinculo.instalado().equals(mapa.get(entrada.getKey()))) {
                    if (vinculo.local()) {
                        mapa.put(entrada.getKey(), vinculo.anterior());
                    } else {
                        mapa.remove(entrada.getKey());
                    }
                }
            }
            if (componente.getActionMap().get(DESHACER) == deshacer) {
                componente.getActionMap().put(DESHACER, deshacerAnterior);
            }
            if (componente.getActionMap().get(REHACER) == rehacer) {
                componente.getActionMap().put(REHACER, rehacerAnterior);
            }
        }
    }
}
