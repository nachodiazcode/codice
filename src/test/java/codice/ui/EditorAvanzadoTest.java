package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import codice.Ajustes;
import codice.editor.Cursores.Sel;
import codice.editor.Lenguaje;
import codice.editor.Rendimiento.Nivel;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.fife.ui.rsyntaxtextarea.folding.Fold;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditorAvanzadoTest {
    private Documento documento;
    private JFrame ventana;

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
        edt(() -> {
            documento.cerrar();
            if (ventana != null) {
                ventana.dispose();
            }
        });
    }

    /** Dibujar y medir posiciones necesita un componente con ventana: sin pantalla no se puede. */
    private void mostrar() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "Dibujar el cursor necesita Swing con pantalla");
        ventana = new JFrame("Prueba de cursores de Códice");
        ventana.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        ventana.add(documento.panel);
        ventana.setSize(500, 300);
        ventana.setVisible(true);
        ventana.validate();
    }

    private void cargar(String texto, Lenguaje lenguaje) {
        documento.cargar(texto, "\n", "UTF-8", lenguaje, null);
    }

    private void teclear(char c) {
        KeyEvent e = new KeyEvent(documento.area, KeyEvent.KEY_TYPED, 0, 0, KeyEvent.VK_UNDEFINED, c);
        for (KeyListener l : documento.area.getKeyListeners()) {
            l.keyTyped(e);
        }
        if (!e.isConsumed()) {
            documento.area.replaceSelection(String.valueOf(c));
        }
    }

    private boolean pulsar(int codigo, int mascara) {
        KeyEvent e = new KeyEvent(documento.area, KeyEvent.KEY_PRESSED, 0, mascara, codigo, KeyEvent.CHAR_UNDEFINED);
        for (KeyListener l : documento.area.getKeyListeners()) {
            l.keyPressed(e);
        }
        return e.isConsumed();
    }

    @Test
    void cmdDSumaCursoresYEscribirLosEditaTodosEnUnSoloPasoDeDeshacer() throws Exception {
        edt(() -> {
            cargar("foo bar foo baz foo", Lenguaje.JAVASCRIPT);
            documento.area.setCaretPosition(1);
            documento.seleccionarSiguiente();
            documento.seleccionarSiguiente();
            documento.seleccionarSiguiente();
            assertTrue(documento.cursores.activo());
            assertEquals(3, documento.cursores.cantidad());

            teclear('X');
            assertEquals("X bar X baz X", documento.area.getText());
            teclear('Y');
            assertEquals("XY bar XY baz XY", documento.area.getText());
            assertTrue(documento.cursores.activo());

            pulsar(KeyEvent.VK_BACK_SPACE, 0);
            assertEquals("X bar X baz X", documento.area.getText());

            documento.area.undoLastAction();
            assertEquals("XY bar XY baz XY", documento.area.getText());
            assertFalse(documento.cursores.activo(), "deshacer apaga el multicursor");
        });
    }

    @Test
    void todasLasCoincidenciasYEscaparVuelvenAUnSoloCursor() throws Exception {
        edt(() -> {
            cargar("a = 1; a = a + 1", Lenguaje.JAVASCRIPT);
            documento.area.setCaretPosition(0);
            documento.seleccionarTodasIguales();
            assertEquals(3, documento.cursores.cantidad());
            assertTrue(pulsar(KeyEvent.VK_ESCAPE, 0));
            assertFalse(documento.cursores.activo());
            assertEquals("a = 1; a = a + 1", documento.area.getText());
        });
    }

    @Test
    void cursorArribaYAbajoYFlechasMuevenTodos() throws Exception {
        edt(() -> {
            cargar("abc\ndef\nghi", Lenguaje.TEXTO);
            documento.area.setCaretPosition(5);
            documento.cursorArriba();
            documento.cursorAbajo();
            assertEquals(3, documento.cursores.cantidad());
            teclear('-');
            assertEquals("a-bc\nd-ef\ng-hi", documento.area.getText());
            assertTrue(pulsar(KeyEvent.VK_END, 0));
            teclear('!');
            assertEquals("a-bc!\nd-ef!\ng-hi!", documento.area.getText());
        });
    }

    @Test
    void enterMantieneLaSangriaDeCadaLinea() throws Exception {
        edt(() -> {
            cargar("  uno\n    dos", Lenguaje.TEXTO);
            documento.cursores.establecer(List.of(Sel.cursor(5), Sel.cursor(13)));
            pulsar(KeyEvent.VK_ENTER, 0);
            assertEquals("  uno\n  \n    dos\n    ", documento.area.getText());
        });
    }

    @Test
    void unClicSinAltApagaElMulticursorYConAltSumaOtro() throws Exception {
        edt(() -> {
            mostrar();
            cargar("uno dos tres", Lenguaje.TEXTO);
            documento.area.setCaretPosition(0);
            documento.cursores.establecer(List.of(Sel.cursor(0), Sel.cursor(4)));
            assertTrue(documento.cursores.activo());

            clic(documento.area.getText().length(), InputEvent.ALT_DOWN_MASK);
            assertEquals(3, documento.cursores.cantidad());
            // Alt+clic sobre un cursor existente lo quita.
            clic(4, InputEvent.ALT_DOWN_MASK);
            assertEquals(2, documento.cursores.cantidad());

            clic(2, 0);
            assertFalse(documento.cursores.activo());
        });
    }

    private void clic(int posicion, int mascara) throws Exception {
        Rectangle2D r = documento.area.modelToView2D(posicion);
        MouseEvent e = new MouseEvent(documento.area, MouseEvent.MOUSE_PRESSED, 0,
                mascara | InputEvent.BUTTON1_DOWN_MASK, (int) r.getX() + 1, (int) r.getY() + 2, 1, false,
                MouseEvent.BUTTON1);
        for (MouseListener l : documento.area.getMouseListeners()) {
            if (e.isConsumed()) {
                break;
            }
            l.mousePressed(e);
        }
    }

    @Test
    void copiarYPegarRepartenUnaLineaPorCursor() throws Exception {
        edt(() -> {
            cargar("a\nb\nc", Lenguaje.TEXTO);
            documento.area.setCaretPosition(0);
            documento.cursores.establecer(List.of(new Sel(0, 1), new Sel(2, 3), new Sel(4, 5)));
            documento.copiar();
            documento.cursores.establecer(List.of(Sel.cursor(1), Sel.cursor(3), Sel.cursor(5)));
            documento.pegar();
            assertEquals("aa\nbb\ncc", documento.area.getText());
        });
    }

    @Test
    void elCursorSecundarioSeDibuja() throws Exception {
        edt(() -> {
            mostrar();
            cargar("hola\nmundo", Lenguaje.TEXTO);
            documento.area.setCaretPosition(0);
            BufferedImage sin = pintar();
            documento.cursores.establecer(List.of(Sel.cursor(0), Sel.cursor(7)));
            BufferedImage con = pintar();
            try {
                Rectangle2D r = documento.area.modelToView2D(7);
                int x = (int) r.getX();
                int y = (int) r.getY() + 3;
                assertNotEquals(sin.getRGB(x, y), con.getRGB(x, y), "debe verse una raya en la posición 7");
            } catch (javax.swing.text.BadLocationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private BufferedImage pintar() {
        BufferedImage imagen = new BufferedImage(documento.area.getWidth(), documento.area.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        documento.area.paint(g);
        g.dispose();
        return imagen;
    }

    @Test
    void plegarYDesplegarTodoEnJava() throws Exception {
        edt(() -> {
            cargar("""
                    class A {
                        void uno() {
                            int x = 1;
                        }

                        void dos() {
                            int y = 2;
                        }
                    }
                    """, Lenguaje.JAVA);
            assertTrue(documento.area.isCodeFoldingEnabled());
            documento.area.getFoldManager().reparse();
            assertEquals(0, documento.area.getFoldManager().getHiddenLineCount());
            documento.plegarTodo();
            assertTrue(documento.area.getFoldManager().getHiddenLineCount() > 0);
            documento.desplegarTodo();
            assertEquals(0, documento.area.getFoldManager().getHiddenLineCount());
        });
    }

    @Test
    void irALineaDesplegaLaRegionEscondida() throws Exception {
        edt(() -> {
            cargar("function a() {\n  uno();\n  dos();\n}\nfunction b() {}\n", Lenguaje.JAVASCRIPT);
            documento.area.getFoldManager().reparse();
            documento.plegarTodo();
            assertTrue(documento.area.getFoldManager().isLineHidden(1));
            documento.irALinea(2);
            assertFalse(documento.area.getFoldManager().isLineHidden(1));
            assertEquals(1, documento.area.getCaretLineNumber());
        });
    }

    @Test
    void markdownSePlieraPorSecciones() throws Exception {
        edt(() -> {
            cargar("# Uno\ntexto\n## Sub\nmás\n# Dos\nfin\n", Lenguaje.MARKDOWN);
            documento.area.getFoldManager().reparse();
            assertEquals(2, documento.area.getFoldManager().getFoldCount());
            Fold uno = documento.area.getFoldManager().getFold(0);
            assertEquals(0, uno.getStartLine());
            assertEquals(3, uno.getEndLine());
            assertEquals(1, uno.getChildCount());
            documento.plegarTodo();
            assertTrue(documento.area.getFoldManager().isLineHidden(1));
        });
    }

    @Test
    void archivosGrandesPasanAModoLivianoSinPlegadoNiMapa() throws Exception {
        edt(() -> {
            cargar("class A {}\n", Lenguaje.JAVA);
            assertEquals(Nivel.NORMAL, documento.nivel);
            assertTrue(documento.area.isCodeFoldingEnabled());
            assertTrue(documento.mapa.isVisible());

            cargar("int x = 1;\n".repeat(45_000), Lenguaje.JAVA);
            assertEquals(Nivel.LIVIANO, documento.nivel);
            assertTrue(documento.modoRecortado());
            assertFalse(documento.area.isCodeFoldingEnabled());
            assertFalse(documento.area.getMarkOccurrences());
            assertFalse(documento.mapa.isVisible());
            assertEquals("text/java", documento.area.getSyntaxEditingStyle());

            // Al volver a un archivo pequeño todo se enciende otra vez.
            cargar("class B {}\n", Lenguaje.JAVA);
            assertEquals(Nivel.NORMAL, documento.nivel);
            assertTrue(documento.area.isCodeFoldingEnabled());
            assertTrue(documento.mapa.isVisible());
        });
    }

    @Test
    void unMinificadoGigantePierdeTambienElColor() throws Exception {
        edt(() -> {
            cargar("var a=1;".repeat(9_000), Lenguaje.JAVASCRIPT);
            assertEquals(Nivel.MINIMO, documento.nivel);
            assertEquals("text/plain", documento.area.getSyntaxEditingStyle());
            assertFalse(documento.area.isBracketMatchingEnabled());
        });
    }

    @Test
    void simbolosYPalabraBajoElCursor() throws Exception {
        edt(() -> {
            cargar("class Uno {\n  void dos() {\n  }\n}\n", Lenguaje.JAVA);
            assertEquals(List.of("Uno", "dos"),
                    documento.simbolos().stream().map(s -> s.nombre()).toList());
            documento.area.setCaretPosition(documento.area.getText().indexOf("dos") + 1);
            assertEquals("dos", documento.palabraBajoElCursor());
        });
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
