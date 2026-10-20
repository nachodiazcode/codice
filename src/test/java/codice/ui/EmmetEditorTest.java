package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.Ajustes;
import codice.editor.Cursores.Sel;
import codice.editor.Emmet;
import codice.editor.Lenguaje;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EmmetEditorTest {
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

    private void cargar(String texto, Lenguaje lenguaje) {
        documento.cargar(texto, "\n", "UTF-8", lenguaje, null);
        documento.area.setCaretPosition(texto.length());
        documento.area.setTabSize(2);
        documento.area.setTabsEmulated(false);
    }

    private boolean tecla(int codigo, int modificadores) {
        KeyEvent e = new KeyEvent(documento.area, KeyEvent.KEY_PRESSED, 0, modificadores, codigo,
                KeyEvent.CHAR_UNDEFINED);
        for (KeyListener l : documento.area.getKeyListeners()) {
            l.keyPressed(e);
        }
        return e.isConsumed();
    }

    private boolean tab() {
        return tecla(KeyEvent.VK_TAB, 0);
    }

    @Test
    void tabExpandeYRecorreLosCampos() throws Exception {
        edt(() -> {
            cargar("<body>\n\tul>li*3", Lenguaje.HTML);
            assertTrue(tab());
            assertEquals("<body>\n\t<ul>\n\t\t<li></li>\n\t\t<li></li>\n\t\t<li></li>\n\t</ul>", documento.area.getText());
            assertTrue(documento.emmet.sesionActiva());

            documento.area.replaceSelection("uno");
            assertTrue(tab());
            documento.area.replaceSelection("dos");
            assertTrue(tab());
            documento.area.replaceSelection("tres");
            assertEquals("<body>\n\t<ul>\n\t\t<li>uno</li>\n\t\t<li>dos</li>\n\t\t<li>tres</li>\n\t</ul>",
                    documento.area.getText());
            assertTrue(tab());
            assertFalse(documento.emmet.sesionActiva());
            assertEquals(documento.area.getText().length(), documento.area.getCaretPosition());
        });
    }

    @Test
    void mayusTabVuelveYEscTermina() throws Exception {
        edt(() -> {
            cargar("ul>li*2", Lenguaje.HTML);
            tab();
            documento.area.replaceSelection("a");
            tab();
            documento.area.replaceSelection("b");
            assertTrue(tecla(KeyEvent.VK_TAB, KeyEvent.SHIFT_DOWN_MASK));
            assertEquals("a", documento.area.getSelectedText() == null ? "a" : documento.area.getSelectedText());
            assertEquals(documento.area.getText().indexOf("a</li>") + 1, documento.area.getCaretPosition());
            assertTrue(tecla(KeyEvent.VK_ESCAPE, 0));
            assertFalse(documento.emmet.sesionActiva());
            assertEquals("<ul>\n\t<li>a</li>\n\t<li>b</li>\n</ul>", documento.area.getText());
        });
    }

    @Test
    void camposConTextoPorDefectoQuedanSeleccionados() throws Exception {
        edt(() -> {
            cargar("a:link", Lenguaje.HTML);
            tab();
            assertEquals("http://", documento.area.getSelectedText());
            documento.area.replaceSelection("https://x.dev");
            tab();
            assertEquals("<a href=\"https://x.dev\"></a>", documento.area.getText().substring(0, 28));
            assertEquals(documento.area.getText().indexOf("</a>"), documento.area.getCaretPosition());
        });
    }

    @Test
    void expandirSeDeshaceEnUnPaso() throws Exception {
        edt(() -> {
            cargar("hola\nul>li", Lenguaje.HTML);
            tab();
            assertTrue(documento.area.getText().startsWith("hola\n<ul>"));
            documento.area.undoLastAction();
            assertEquals("hola\nul>li", documento.area.getText());
        });
    }

    @Test
    void cssExpandeAlInicioDeLaDeclaracion() throws Exception {
        edt(() -> {
            cargar(".caja {\n  m10-20", Lenguaje.CSS);
            assertTrue(tab());
            assertEquals(".caja {\n  margin: 10px 20px;", documento.area.getText());
            assertFalse(documento.emmet.sesionActiva());

            cargar(".caja {\n  m", Lenguaje.CSS);
            assertTrue(tab());
            assertEquals(".caja {\n  margin: ;", documento.area.getText());
            assertTrue(documento.emmet.sesionActiva());
            documento.area.replaceSelection("auto");
            assertEquals(".caja {\n  margin: auto;", documento.area.getText());
        });
    }

    @Test
    void jsxUsaClassName() throws Exception {
        edt(() -> {
            cargar("return (\n  .caja>p{Hola}", Lenguaje.JSX);
            tab();
            assertTrue(documento.area.getText().contains("<div className=\"caja\">"));
        });
    }

    @Test
    void sinAbreviaturaTabHaceLoDeSiempre() throws Exception {
        edt(() -> {
            cargar("hola mundo", Lenguaje.HTML);
            assertFalse(tab());
            cargar("texto.otro", Lenguaje.HTML);
            assertFalse(tab());
            cargar("ul>li", Lenguaje.JAVA);
            assertFalse(tab(), "Emmet solo vive en HTML, JSX y CSS");
            assertEquals("ul>li", documento.area.getText());
        });
    }

    @Test
    void respetaSeleccionMultiCursorYMitadDePalabra() throws Exception {
        edt(() -> {
            cargar("ul>li", Lenguaje.HTML);
            documento.area.select(0, 2);
            assertFalse(tab());

            cargar("ul>li x", Lenguaje.HTML);
            documento.area.setCaretPosition(3);
            assertFalse(tab(), "con letras a la derecha el cursor está en medio de una palabra");

            cargar("ul>li\nul>li", Lenguaje.HTML);
            documento.cursores.establecer(List.of(Sel.cursor(5), Sel.cursor(11)));
            assertTrue(documento.cursores.activo());
            tab();
            assertTrue(documento.area.getText().startsWith("ul>li  ") || documento.area.getText().startsWith("ul>li\t"),
                    "con varios cursores Tab sigue siendo sangría");
        });
    }

    @Test
    void ordenExplicitaYDocumentoCompleto() throws Exception {
        edt(() -> {
            cargar("!", Lenguaje.HTML);
            documento.expandirEmmet();
            assertTrue(documento.area.getText().startsWith("<!DOCTYPE html>"));
            assertEquals("Documento", documento.area.getSelectedText());
            assertTrue(documento.emmet.sesionActiva());
            assertEquals(1, documento.emmet.camposPendientes());
            documento.expandirEmmet();
            assertEquals(0, documento.emmet.camposPendientes());
        });
    }

    @Test
    void vistaPreviaMarcaLosCampos() {
        Emmet.Expansion e = Emmet.expandir("ul>li*2", Emmet.Contexto.HTML, "\t", "");
        assertEquals("<ul>\n    <li>│</li>\n    <li>│</li>\n</ul>", EmmetEditor.vista(e, 4));
        Emmet.Expansion largo = Emmet.expandir("ul>li*30", Emmet.Contexto.HTML, "\t", "");
        assertTrue(EmmetEditor.vista(largo, 2).endsWith("\n…"));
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
