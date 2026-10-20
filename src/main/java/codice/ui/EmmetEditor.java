package codice.ui;

import codice.TemaInterfaz;
import codice.editor.Emmet;
import codice.editor.Emmet.Campo;
import codice.editor.Emmet.Contexto;
import codice.editor.Emmet.Expansion;
import codice.editor.Emmet.Hallazgo;
import codice.editor.Lenguaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Shape;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

/**
 * Emmet dentro del editor: Tab expande la abreviatura que hay antes del cursor, y los campos que deja
 * se recorren con Tab y Mayús+Tab. Mientras se escribe una abreviatura con operadores se ve su resultado.
 */
final class EmmetEditor {
    private final RSyntaxTextArea area;
    private final Supplier<Lenguaje> lenguaje;
    private final BooleanSupplier ocupado;
    private final Runnable alExpandir;
    private final List<int[]> campos = new ArrayList<>();
    private final List<Object> marcas = new ArrayList<>();
    private int actual = -1;
    private int regionInicio;
    private int regionFin;
    private boolean aplicando;
    private boolean previaPendiente;
    private Popup previa;
    private String textoPrevia = "";

    EmmetEditor(RSyntaxTextArea area, Supplier<Lenguaje> lenguaje, BooleanSupplier ocupado, Runnable alExpandir) {
        this.area = area;
        this.lenguaje = lenguaje;
        this.ocupado = ocupado;
        this.alExpandir = alExpandir;
        instalar();
    }

    boolean sesionActiva() {
        return actual >= 0;
    }

    boolean previaActiva() {
        return previa != null;
    }

    int camposPendientes() {
        return actual < 0 ? 0 : campos.size() - actual - 1;
    }

    /** Expande la abreviatura antes del cursor; con una sesión abierta, pasa al campo siguiente. */
    boolean expandir() {
        if (sesionActiva()) {
            siguiente();
            return true;
        }
        Contexto contexto = Emmet.contexto(lenguaje.get());
        if (contexto == null || !area.isEditable() || area.getSelectionStart() != area.getSelectionEnd()) {
            return false;
        }
        int[] linea = new int[1];
        Hallazgo h = hallazgo(contexto, linea);
        if (h == null) {
            return false;
        }
        int desde = linea[0] + h.inicio();
        int hasta = area.getCaretPosition();
        ocultarPrevia();
        alExpandir.run();
        aplicando = true;
        area.beginAtomicEdit();
        try {
            area.replaceRange(h.expansion().texto(), desde, hasta);
        } finally {
            area.endAtomicEdit();
            aplicando = false;
        }
        empezar(desde, h.expansion());
        return true;
    }

    /** Rodea la selección (o la línea) con una abreviatura que se pide al momento. */
    boolean envolver() {
        if (!area.isEditable()) {
            return false;
        }
        Contexto contexto = Emmet.contexto(lenguaje.get());
        if (contexto == Contexto.CSS) {
            JOptionPane.showMessageDialog(area, "Envolver sirve para HTML y JSX.", "Códice",
                    JOptionPane.INFORMATION_MESSAGE);
            return false;
        }
        if (contexto == null) {
            contexto = Contexto.HTML;
        }
        try {
            int a = area.getSelectionStart();
            int b = area.getSelectionEnd();
            int lineaInicio = area.getLineOfOffset(a);
            int inicioLinea = area.getLineStartOffset(lineaInicio);
            if (a == b) {
                b = area.getLineEndOffset(lineaInicio);
                a = inicioLinea;
            }
            while (b > a && area.getText(b - 1, 1).equals("\n")) {
                b--;
            }
            String linea = area.getText(inicioLinea, area.getLineEndOffset(lineaInicio) - inicioLinea);
            int sangria = espaciosIniciales(linea);
            a = Math.max(a, inicioLinea + Math.min(sangria, linea.length()));
            if (b <= a) {
                JOptionPane.showMessageDialog(area, "Selecciona algo para envolver.", "Códice",
                        JOptionPane.INFORMATION_MESSAGE);
                return false;
            }
            String contenido = area.getText(a, b - a);
            String abreviatura = (String) JOptionPane.showInputDialog(area,
                    "Abreviatura (por ejemplo div.caja, ul>li* o a[href=#]):", "Envolver con Emmet",
                    JOptionPane.PLAIN_MESSAGE, null, null, "div");
            if (abreviatura == null || abreviatura.isBlank()) {
                return false;
            }
            Expansion e = Emmet.envolver(abreviatura.strip(), contenido, contexto, unidad(),
                    linea.substring(0, Math.min(sangria, linea.length())));
            if (e == null) {
                JOptionPane.showMessageDialog(area, "No entiendo la abreviatura «" + abreviatura.strip() + "».",
                        "Códice", JOptionPane.INFORMATION_MESSAGE);
                return false;
            }
            ocultarPrevia();
            alExpandir.run();
            aplicando = true;
            area.beginAtomicEdit();
            try {
                area.replaceRange(e.texto(), a, b);
            } finally {
                area.endAtomicEdit();
                aplicando = false;
            }
            empezar(a, e);
            return true;
        } catch (BadLocationException e) {
            return false;
        }
    }

    boolean siguiente() {
        if (!sesionActiva()) {
            return false;
        }
        if (actual + 1 < campos.size()) {
            actual++;
            seleccionar();
        } else {
            int fin = regionFin;
            terminar();
            aplicando = true;
            try {
                area.setCaretPosition(Math.min(fin, area.getDocument().getLength()));
            } finally {
                aplicando = false;
            }
        }
        return true;
    }

    boolean anterior() {
        if (!sesionActiva()) {
            return false;
        }
        if (actual > 0) {
            actual--;
            seleccionar();
        }
        return true;
    }

    void terminar() {
        campos.clear();
        actual = -1;
        quitarMarcas();
    }

    void cerrar() {
        terminar();
        ocultarPrevia();
    }

    // ---------------------------------------------------------------- sesión de campos

    private void empezar(int origen, Expansion e) {
        terminar();
        regionInicio = origen;
        regionFin = origen + e.texto().length();
        for (Campo c : e.campos()) {
            campos.add(new int[] {origen + c.inicio(), origen + c.fin()});
        }
        aplicando = true;
        try {
            if (campos.isEmpty()) {
                area.setCaretPosition(regionFin);
                return;
            }
            actual = 0;
            seleccionar();
        } finally {
            aplicando = false;
        }
    }

    private void seleccionar() {
        boolean antes = aplicando;
        aplicando = true;
        try {
            int[] c = campos.get(actual);
            area.getFoldManager().ensureOffsetNotInClosedFold(c[0]);
            area.setCaretPosition(c[0]);
            if (c[1] > c[0]) {
                area.moveCaretPosition(c[1]);
            }
            refrescarMarcas();
        } finally {
            aplicando = antes;
        }
    }

    private void refrescarMarcas() {
        quitarMarcas();
        if (!sesionActiva()) {
            return;
        }
        Highlighter resaltador = area.getHighlighter();
        Color acento = TemaInterfaz.ACENTO;
        Color suave = new Color(acento.getRed(), acento.getGreen(), acento.getBlue(), 70);
        try {
            for (int k = 0; k < campos.size(); k++) {
                if (k == actual) {
                    continue;
                }
                int[] c = campos.get(k);
                if (c[1] > c[0]) {
                    marcas.add(resaltador.addHighlight(c[0], c[1], new DefaultHighlighter.DefaultHighlightPainter(suave)));
                } else {
                    marcas.add(resaltador.addHighlight(c[0], c[0], new PintorHueco(suave)));
                }
            }
        } catch (BadLocationException ignorada) {
            // Un campo quedó fuera del texto: se queda sin marca.
        }
        area.repaint();
    }

    private void quitarMarcas() {
        Highlighter resaltador = area.getHighlighter();
        for (Object marca : marcas) {
            resaltador.removeHighlight(marca);
        }
        marcas.clear();
    }

    private void alInsertar(int desplazamiento, int largo) {
        for (int k = 0; k < campos.size(); k++) {
            int[] c = campos.get(k);
            if (k == actual) {
                if (desplazamiento < c[0]) {
                    c[0] += largo;
                    c[1] += largo;
                } else if (desplazamiento <= c[1]) {
                    c[1] += largo;
                }
            } else if (desplazamiento <= c[0]) {
                c[0] += largo;
                c[1] += largo;
            } else if (desplazamiento < c[1]) {
                c[1] += largo;
            }
        }
        if (desplazamiento < regionInicio) {
            regionInicio += largo;
            regionFin += largo;
        } else if (desplazamiento < regionFin) {
            regionFin += largo;
        }
    }

    private void alBorrar(int desplazamiento, int largo) {
        for (int[] c : campos) {
            c[0] = c[0] <= desplazamiento ? c[0] : Math.max(desplazamiento, c[0] - largo);
            c[1] = c[1] <= desplazamiento ? c[1] : Math.max(desplazamiento, c[1] - largo);
        }
        regionInicio = regionInicio <= desplazamiento ? regionInicio : Math.max(desplazamiento, regionInicio - largo);
        regionFin = regionFin <= desplazamiento ? regionFin : Math.max(desplazamiento, regionFin - largo);
    }

    // ---------------------------------------------------------------- búsqueda y vista previa

    /** La abreviatura antes del cursor; {@code inicioLinea[0]} recibe el desplazamiento donde empieza esa línea. */
    private Hallazgo hallazgo(Contexto contexto, int[] inicioLinea) {
        try {
            int cursor = area.getCaretPosition();
            int linea = area.getLineOfOffset(cursor);
            int inicio = area.getLineStartOffset(linea);
            if (cursor < area.getDocument().getLength()
                    && Character.isLetterOrDigit(area.getText(cursor, 1).charAt(0))) {
                return null;
            }
            String hastaCursor = area.getText(inicio, cursor - inicio);
            inicioLinea[0] = inicio;
            String base = hastaCursor.substring(0, Math.min(espaciosIniciales(hastaCursor), hastaCursor.length()));
            return Emmet.buscar(hastaCursor, hastaCursor.length(), contexto, unidad(), base);
        } catch (BadLocationException e) {
            return null;
        }
    }

    private String unidad() {
        return area.getTabsEmulated() ? " ".repeat(Math.max(1, area.getTabSize())) : "\t";
    }

    private static int espaciosIniciales(String linea) {
        int n = 0;
        while (n < linea.length() && (linea.charAt(n) == ' ' || linea.charAt(n) == '\t')) {
            n++;
        }
        return n;
    }

    private void pedirPrevia() {
        if (previaPendiente) {
            return;
        }
        previaPendiente = true;
        SwingUtilities.invokeLater(this::actualizarPrevia);
    }

    private void actualizarPrevia() {
        previaPendiente = false;
        Contexto contexto = Emmet.contexto(lenguaje.get());
        if (contexto == null || aplicando || sesionActiva() || ocupado.getAsBoolean() || !area.isShowing()
                || !area.isFocusOwner() || area.getSelectionStart() != area.getSelectionEnd()) {
            ocultarPrevia();
            return;
        }
        Hallazgo h = hallazgo(contexto, new int[1]);
        if (h == null || !Emmet.conOperadores(h.abreviatura(), contexto)) {
            ocultarPrevia();
            return;
        }
        mostrarPrevia(h.expansion(), h.abreviatura());
    }

    /** El resultado con «│» donde quedarían los campos, para ver adónde va a saltar Tab. */
    static String vista(Expansion e, int tabulador) {
        StringBuilder sb = new StringBuilder(e.texto());
        for (int k = e.campos().size() - 1; k >= 0; k--) {
            Campo c = e.campos().get(k);
            if (c.vacio()) {
                sb.insert(c.inicio(), '│');
            }
        }
        String texto = sb.toString().replace("\t", " ".repeat(tabulador));
        String[] lineas = texto.split("\n", -1);
        if (lineas.length > 14) {
            return String.join("\n", java.util.Arrays.copyOf(lineas, 14)) + "\n…";
        }
        return texto;
    }

    private void mostrarPrevia(Expansion e, String abreviatura) {
        String contenido = vista(e, Math.max(1, Math.min(4, area.getTabSize())));
        if (previa != null && contenido.equals(textoPrevia)) {
            return;
        }
        ocultarPrevia();
        alExpandir.run();
        try {
            Rectangle2D r = area.modelToView2D(area.getCaretPosition());
            if (r == null) {
                return;
            }
            JTextArea cuerpo = new JTextArea(contenido);
            cuerpo.setEditable(false);
            cuerpo.setFocusable(false);
            cuerpo.setFont(TemaInterfaz.fuenteEditor(12));
            cuerpo.setBackground(TemaInterfaz.ELEVADO);
            cuerpo.setForeground(TemaInterfaz.TEXTO);
            cuerpo.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
            JLabel titulo = new JLabel("Emmet · " + abreviatura + "   (Tab para expandir)");
            titulo.setForeground(TemaInterfaz.TENUE);
            titulo.setFont(titulo.getFont().deriveFont(11f));
            titulo.setBorder(BorderFactory.createEmptyBorder(6, 10, 0, 10));
            JPanel panel = new JPanel(new BorderLayout());
            panel.setBackground(TemaInterfaz.ELEVADO);
            panel.setBorder(BorderFactory.createLineBorder(TemaInterfaz.ACENTO));
            panel.add(titulo, BorderLayout.NORTH);
            panel.add(cuerpo, BorderLayout.CENTER);
            Point p = new Point((int) r.getX(), (int) (r.getY() + r.getHeight() + 4));
            SwingUtilities.convertPointToScreen(p, area);
            previa = PopupFactory.getSharedInstance().getPopup(area, panel, p.x, p.y);
            textoPrevia = contenido;
            previa.show();
        } catch (BadLocationException | RuntimeException ignorada) {
            previa = null;
        }
    }

    void ocultarPrevia() {
        if (previa != null) {
            previa.hide();
            previa = null;
            textoPrevia = "";
        }
    }

    // ---------------------------------------------------------------- eventos

    private void instalar() {
        area.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.isConsumed()) {
                    return;
                }
                int modificadores = e.getModifiersEx();
                if (e.getKeyCode() == KeyEvent.VK_TAB && modificadores == 0) {
                    if (sesionActiva()) {
                        siguiente();
                        e.consume();
                    } else if (!ocupado.getAsBoolean() && expandir()) {
                        e.consume();
                    }
                } else if (e.getKeyCode() == KeyEvent.VK_TAB && modificadores == KeyEvent.SHIFT_DOWN_MASK
                        && sesionActiva()) {
                    anterior();
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    if (sesionActiva()) {
                        terminar();
                        e.consume();
                    } else if (previaActiva()) {
                        ocultarPrevia();
                    }
                }
            }
        });
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                if (!aplicando && sesionActiva()) {
                    alInsertar(e.getOffset(), e.getLength());
                    SwingUtilities.invokeLater(EmmetEditor.this::refrescarMarcas);
                }
                pedirPrevia();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                if (!aplicando && sesionActiva()) {
                    alBorrar(e.getOffset(), e.getLength());
                    SwingUtilities.invokeLater(EmmetEditor.this::refrescarMarcas);
                }
                pedirPrevia();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        area.addCaretListener(e -> {
            if (aplicando) {
                return;
            }
            if (sesionActiva()) {
                int c = area.getCaretPosition();
                if (c < regionInicio || c > regionFin) {
                    terminar();
                }
            }
            pedirPrevia();
        });
        area.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                ocultarPrevia();
            }
        });
    }

    /** Raya fina donde queda un campo vacío. */
    private static final class PintorHueco implements Highlighter.HighlightPainter {
        private final Color color;

        PintorHueco(Color color) {
            this.color = color;
        }

        @Override
        public void paint(Graphics g, int desde, int hasta, Shape limites, JTextComponent componente) {
            try {
                Rectangle2D r = componente.modelToView2D(desde);
                if (r != null) {
                    g.setColor(color);
                    g.fillRect((int) r.getX(), (int) r.getY() + 1, 2, Math.max(1, (int) r.getHeight() - 2));
                }
            } catch (BadLocationException ignorada) {
                // El campo se movió mientras se dibujaba.
            }
        }
    }
}
