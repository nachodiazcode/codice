package codice.ui;

import codice.editor.Cursores;
import codice.editor.Cursores.Direccion;
import codice.editor.Cursores.Edicion;
import codice.editor.Cursores.Resultado;
import codice.editor.Cursores.Sel;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.Segment;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

/**
 * Varios cursores en un mismo editor, como en VS Code. El cursor principal es el del propio editor;
 * los demás se dibujan con el resaltador. Mientras hay más de uno, escribir, borrar, mover, copiar y pegar
 * se aplican a todos en un solo paso para deshacer. Cualquier otra cosa (un clic, deshacer, otra orden)
 * los apaga y deja uno solo.
 */
final class CursoresMultiples {
    private final RSyntaxTextArea area;
    private final Runnable alEditar;
    private final Runnable alCambiar;
    private final List<Object> marcas = new ArrayList<>();
    /** Vacía si no hay multicursor; si no, al menos dos, y la última es la principal. */
    private List<Sel> todas = List.of();
    private boolean aplicando;

    CursoresMultiples(RSyntaxTextArea area, Runnable alEditar, Runnable alCambiar) {
        this.area = area;
        this.alEditar = alEditar;
        this.alCambiar = alCambiar;
        instalar();
    }

    boolean activo() {
        return todas.size() > 1;
    }

    int cantidad() {
        return Math.max(1, todas.size());
    }

    /** Todas las selecciones, incluida la principal. Con un solo cursor, la selección del editor. */
    List<Sel> actuales() {
        if (activo()) {
            return todas;
        }
        return List.of(new Sel(area.getCaret().getMark(), area.getCaretPosition()));
    }

    void sumarSiguiente() {
        establecer(Cursores.sumarSiguiente(texto(), actuales()));
    }

    void todasIguales() {
        establecer(Cursores.todasIguales(texto(), actuales()));
    }

    void sumarEnLinea(boolean arriba) {
        establecer(Cursores.sumarEnLinea(texto(), actuales(), arriba));
    }

    void alFinalDeCadaLinea() {
        establecer(Cursores.alFinalDeCadaLinea(texto(), actuales()));
    }

    void limpiar() {
        if (todas.isEmpty() && marcas.isEmpty()) {
            return;
        }
        boolean antes = aplicando;
        aplicando = true;
        try {
            quitarMarcas();
            if (!todas.isEmpty()) {
                Sel principal = todas.get(todas.size() - 1);
                todas = List.of();
                seleccionarPrincipal(principal);
            }
        } finally {
            aplicando = antes;
        }
        alCambiar.run();
    }

    /** Fija las selecciones; la última pasa a ser la del editor. Con menos de dos vuelve al modo normal. */
    void establecer(List<Sel> nuevas) {
        if (nuevas == null || nuevas.isEmpty()) {
            return;
        }
        boolean antes = aplicando;
        aplicando = true;
        try {
            quitarMarcas();
            Sel principal = nuevas.get(nuevas.size() - 1);
            if (nuevas.size() < 2) {
                todas = List.of();
                seleccionarPrincipal(principal);
                return;
            }
            todas = List.copyOf(nuevas);
            seleccionarPrincipal(principal);
            pintarOtras();
        } finally {
            aplicando = antes;
        }
        area.repaint();
        alCambiar.run();
    }

    void escribir(String texto) {
        if (activo() && !texto.isEmpty()) {
            aplicar(Cursores.reemplazar(texto(), todas, s -> texto));
        }
    }

    void borrar(boolean atras) {
        if (activo()) {
            aplicar(Cursores.borrar(texto(), todas, atras));
        }
    }

    void saltoDeLinea() {
        if (activo()) {
            CharSequence t = texto();
            aplicar(Cursores.reemplazar(t, todas, s -> "\n" + Cursores.sangria(t, s.inicio())));
        }
    }

    void tabulador() {
        if (!activo()) {
            return;
        }
        CharSequence t = texto();
        int ancho = Math.max(1, area.getTabSize());
        aplicar(Cursores.reemplazar(t, todas, s -> {
            if (!area.getTabsEmulated()) {
                return "\t";
            }
            int columna = s.inicio() - Cursores.inicioLinea(t, s.inicio());
            return " ".repeat(ancho - columna % ancho);
        }));
    }

    void mover(Direccion direccion, boolean extender) {
        if (activo()) {
            establecer(Cursores.mover(texto(), todas, direccion, extender));
        }
    }

    boolean copiar() {
        if (!activo()) {
            return false;
        }
        String copiado = Cursores.copiar(texto(), todas);
        if (!copiado.isEmpty()) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(copiado), null);
        }
        return true;
    }

    boolean cortar() {
        if (!activo()) {
            return false;
        }
        copiar();
        aplicar(Cursores.reemplazar(texto(), todas, s -> ""));
        return true;
    }

    boolean pegar() {
        if (!activo()) {
            return false;
        }
        String pegado;
        try {
            pegado = (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
        } catch (Exception e) {
            return true;
        }
        List<String> partes = Cursores.repartir(pegado, Cursores.normalizar(todas).size());
        AtomicInteger i = new AtomicInteger();
        aplicar(Cursores.reemplazar(texto(), todas, s -> partes.get(Math.min(i.getAndIncrement(), partes.size() - 1))));
        return true;
    }

    private CharSequence texto() {
        Segment segmento = new Segment();
        segmento.setPartialReturn(false);
        try {
            area.getDocument().getText(0, area.getDocument().getLength(), segmento);
        } catch (BadLocationException e) {
            return "";
        }
        return segmento;
    }

    private void aplicar(Resultado resultado) {
        boolean antes = aplicando;
        aplicando = true;
        try {
            alEditar.run();
            area.beginAtomicEdit();
            try {
                List<Edicion> ediciones = resultado.ediciones();
                for (int i = ediciones.size() - 1; i >= 0; i--) {
                    Edicion e = ediciones.get(i);
                    if (e.inicio() != e.fin() || !e.texto().isEmpty()) {
                        area.replaceRange(e.texto(), e.inicio(), e.fin());
                    }
                }
            } finally {
                area.endAtomicEdit();
            }
        } finally {
            aplicando = antes;
        }
        establecer(resultado.selecciones());
    }

    private void seleccionarPrincipal(Sel principal) {
        int largo = area.getDocument().getLength();
        int ancla = Math.max(0, Math.min(largo, principal.ancla()));
        int cabeza = Math.max(0, Math.min(largo, principal.cabeza()));
        area.setCaretPosition(ancla);
        if (cabeza != ancla) {
            area.moveCaretPosition(cabeza);
        }
    }

    private void pintarOtras() {
        Highlighter resaltador = area.getHighlighter();
        Highlighter.HighlightPainter seleccion = new DefaultHighlighter.DefaultHighlightPainter(area.getSelectionColor());
        Highlighter.HighlightPainter cursor = new PintorCursor();
        try {
            for (int i = 0; i < todas.size() - 1; i++) {
                Sel s = todas.get(i);
                if (!s.vacia()) {
                    marcas.add(resaltador.addHighlight(s.inicio(), s.fin(), seleccion));
                }
                marcas.add(resaltador.addHighlight(s.cabeza(), s.cabeza(), cursor));
            }
        } catch (BadLocationException ignorada) {
            // Un cursor quedó fuera del texto: se dibuja sin él.
        }
    }

    private void quitarMarcas() {
        Highlighter resaltador = area.getHighlighter();
        for (Object marca : marcas) {
            resaltador.removeHighlight(marca);
        }
        marcas.clear();
    }

    private void instalar() {
        // El nuestro va antes que el del cursor del editor: Alt+clic no debe mover el cursor principal.
        MouseListener[] previos = area.getMouseListeners();
        for (MouseListener oyente : previos) {
            area.removeMouseListener(oyente);
        }
        area.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                if (e.isAltDown() && !e.isShiftDown() && !e.isMetaDown() && !e.isControlDown()) {
                    int posicion = area.viewToModel2D(e.getPoint());
                    if (posicion >= 0) {
                        sumarOQuitar(posicion);
                        e.consume();
                    }
                } else {
                    limpiar();
                }
            }
        });
        for (MouseListener oyente : previos) {
            area.addMouseListener(oyente);
        }
        area.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!activo()) {
                    return;
                }
                boolean mando = e.isMetaDown() || e.isControlDown() || e.isAltDown();
                boolean consumir = true;
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_ESCAPE -> limpiar();
                    case KeyEvent.VK_BACK_SPACE -> consumir = mando ? false : hacer(() -> borrar(true));
                    case KeyEvent.VK_DELETE -> consumir = mando ? false : hacer(() -> borrar(false));
                    case KeyEvent.VK_ENTER -> consumir = mando ? false : hacer(CursoresMultiples.this::saltoDeLinea);
                    case KeyEvent.VK_TAB -> consumir = mando || e.isShiftDown() ? false
                            : hacer(CursoresMultiples.this::tabulador);
                    case KeyEvent.VK_LEFT -> consumir = mover(e, mando, Direccion.IZQUIERDA);
                    case KeyEvent.VK_RIGHT -> consumir = mover(e, mando, Direccion.DERECHA);
                    case KeyEvent.VK_UP -> consumir = mover(e, mando, Direccion.ARRIBA);
                    case KeyEvent.VK_DOWN -> consumir = mover(e, mando, Direccion.ABAJO);
                    case KeyEvent.VK_HOME -> consumir = mover(e, mando, Direccion.INICIO);
                    case KeyEvent.VK_END -> consumir = mover(e, mando, Direccion.FIN);
                    default -> consumir = false;
                }
                if (consumir) {
                    e.consume();
                }
            }

            @Override
            public void keyTyped(KeyEvent e) {
                if (!activo()) {
                    return;
                }
                char c = e.getKeyChar();
                boolean atajo = e.isMetaDown() || (e.isControlDown() && !e.isAltDown());
                if (c >= ' ' && c != 127 && c != KeyEvent.CHAR_UNDEFINED && !atajo) {
                    escribir(String.valueOf(c));
                    e.consume();
                }
            }
        });
        area.addCaretListener(e -> {
            if (!aplicando && activo()) {
                Sel principal = todas.get(todas.size() - 1);
                if (area.getCaret().getMark() != principal.ancla() || area.getCaretPosition() != principal.cabeza()) {
                    limpiar();
                }
            }
        });
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                cambio();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                cambio();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }

            private void cambio() {
                if (!aplicando && activo()) {
                    limpiar();
                }
            }
        });
    }

    private boolean mover(KeyEvent e, boolean mando, Direccion direccion) {
        if (mando) {
            return false;
        }
        mover(direccion, e.isShiftDown());
        return true;
    }

    private static boolean hacer(Runnable accion) {
        accion.run();
        return true;
    }

    private void sumarOQuitar(int posicion) {
        List<Sel> base = new ArrayList<>(actuales());
        Sel nuevo = Sel.cursor(posicion);
        if (base.size() > 1 && base.remove(nuevo)) {
            establecer(base);
            return;
        }
        for (Sel s : base) {
            if (s.vacia() && s.cabeza() == posicion) {
                return;
            }
        }
        base.add(nuevo);
        establecer(base);
    }

    /** Raya fina de 2 px donde está cada cursor secundario. */
    private static final class PintorCursor implements Highlighter.HighlightPainter {
        @Override
        public void paint(Graphics g, int desde, int hasta, Shape limites, JTextComponent componente) {
            try {
                Rectangle2D r = componente.modelToView2D(hasta);
                if (r == null) {
                    return;
                }
                g.setColor(componente.getCaretColor());
                Rectangle caja = r.getBounds();
                g.fillRect(caja.x, caja.y, 2, Math.max(1, caja.height));
            } catch (BadLocationException ignorada) {
                // El cursor se movió mientras se dibujaba.
            }
        }
    }
}
