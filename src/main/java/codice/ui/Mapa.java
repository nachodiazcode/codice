package codice.ui;

import codice.TemaInterfaz;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rtextarea.RTextScrollPane;

/** Columna estrecha con el documento entero y el recuadro de lo que se está viendo. */
final class Mapa extends JComponent {
    private final RSyntaxTextArea area;
    private final RTextScrollPane scroll;
    private final Timer espera;
    private BufferedImage cache;
    private boolean sucio = true;

    Mapa(RSyntaxTextArea area, RTextScrollPane scroll) {
        this.area = area;
        this.scroll = scroll;
        setOpaque(true);
        setPreferredSize(new Dimension(84, 0));
        setMinimumSize(new Dimension(72, 0));
        setBackground(TemaInterfaz.EDITOR);
        setBorder(javax.swing.BorderFactory.createMatteBorder(0, 1, 0, 0, TemaInterfaz.LINEA));
        espera = new Timer(40, e -> {
            sucio = true;
            repaint();
        });
        espera.setRepeats(false);
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reprogramar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reprogramar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reprogramar();
            }
        });
        scroll.getViewport().addChangeListener(e -> repaint());
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                sucio = true;
                repaint();
            }
        });
        MouseAdapter arrastre = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                desplazar(e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                desplazar(e.getY());
            }
        };
        addMouseListener(arrastre);
        addMouseMotionListener(arrastre);
    }

    /** Con muchas líneas se espera más: reconstruir el mapa en cada tecla frenaría la escritura. */
    private void reprogramar() {
        espera.setInitialDelay(area.getLineCount() > 5000 ? 300 : 40);
        espera.restart();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (sucio) {
            reconstruir();
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(TemaInterfaz.EDITOR);
        g2.fillRect(0, 0, getWidth(), getHeight());
        if (cache != null) {
            g2.drawImage(cache, 0, 0, null);
        }
        int[] vista = vista();
        double fila = altoFila();
        int y0 = (int) (vista[0] * fila);
        int alto = Math.max(10, (int) ((vista[1] - vista[0] + 1) * fila));
        g2.setColor(new Color(255, 255, 255, 26));
        g2.fillRect(0, y0, getWidth(), alto);
        g2.setColor(new Color(224, 176, 122, 160));
        g2.drawRect(1, y0, Math.max(1, getWidth() - 3), Math.max(1, alto - 1));
        g2.dispose();
    }

    private void reconstruir() {
        sucio = false;
        int ancho = getWidth();
        int lineas = Math.max(1, area.getLineCount());
        if (ancho <= 4) {
            cache = null;
            return;
        }
        double fila = altoFila();
        int alto = Math.max(1, Math.min(getHeight(), (int) Math.ceil(lineas * fila)));
        BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        g.setColor(TemaInterfaz.EDITOR);
        g.fillRect(0, 0, ancho, alto);
        SyntaxScheme esquema = area.getSyntaxScheme();
        float columna = (ancho - 6) / 120f;
        // Con más líneas que píxeles se muestrea: una fila de la imagen por cada tanto de líneas.
        boolean muestreo = fila < 1;
        int filas = muestreo ? alto : lineas;
        for (int i = 0; i < filas; i++) {
            int linea = muestreo ? Math.min(lineas - 1, (int) (i / fila)) : i;
            int y = muestreo ? i : (int) (i * fila);
            int h = muestreo ? 1 : Math.max(1, (int) Math.ceil(fila));
            Token token = area.getTokenListForLine(linea);
            int col = 0;
            while (token != null && token.isPaintable()) {
                int largo = token.length();
                if (largo > 0 && !token.isWhitespace()) {
                    Color color = TemaInterfaz.TEXTO;
                    if (esquema != null && esquema.getStyle(token.getType()) != null
                            && esquema.getStyle(token.getType()).foreground != null) {
                        color = esquema.getStyle(token.getType()).foreground;
                    }
                    int x = 3 + (int) (col * columna);
                    int w = Math.max(1, (int) Math.ceil(largo * columna));
                    g.setColor(color);
                    g.fillRect(x, y, w, h);
                }
                col += Math.max(largo, 0);
                token = token.getNextToken();
            }
        }
        g.dispose();
        cache = imagen;
    }

    private double altoFila() {
        int lineas = Math.max(1, area.getLineCount());
        int alto = Math.max(1, getHeight());
        double fila = (double) alto / lineas;
        return Math.min(4, Math.max(fila, 0.0001));
    }

    private int[] vista() {
        Rectangle rect = scroll.getViewport().getViewRect();
        int inicio = lineaEnVista(rect.y);
        int fin = lineaEnVista(rect.y + Math.max(0, rect.height - 1));
        if (fin < inicio) {
            fin = inicio;
        }
        return new int[] {inicio, fin};
    }

    private int lineaEnVista(int y) {
        try {
            int largo = area.getDocument().getLength();
            int off = area.viewToModel2D(new Point(0, Math.max(0, y)));
            if (off < 0) {
                return 0;
            }
            return area.getLineOfOffset(Math.min(off, largo));
        } catch (BadLocationException e) {
            return 0;
        }
    }

    private void desplazar(int yRaton) {
        int lineas = Math.max(1, area.getLineCount());
        int linea = (int) (yRaton / altoFila());
        linea = Math.max(0, Math.min(lineas - 1, linea));
        try {
            Rectangle2D r = area.modelToView2D(area.getLineStartOffset(linea));
            if (r == null) {
                return;
            }
            int alto = scroll.getViewport().getHeight();
            int y = (int) r.getY() - alto / 3;
            int maximo = Math.max(0, area.getHeight() - alto);
            y = Math.max(0, Math.min(maximo, y));
            scroll.getViewport().setViewPosition(new Point(scroll.getViewport().getViewPosition().x, y));
        } catch (BadLocationException ignored) {
            // La línea desapareció mientras se arrastraba.
        }
    }
}
