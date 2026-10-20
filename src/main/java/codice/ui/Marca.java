package codice.ui;

import codice.TemaInterfaz;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * El logotipo de Códice, escrito con su propia tipografía: «códice» en minúsculas, la ó en el color de
 * acento (el acento de «códice» es la firma) y un cursor de bloque que parpadea, como en una terminal.
 */
final class Marca extends JComponent {
    static final String NOMBRE = "códice";
    private static final int ACENTUADA = 1;

    private final int puntos;
    private final Timer parpadeo;
    private boolean cursorVisible = true;

    Marca(int puntos) {
        this.puntos = puntos;
        setOpaque(false);
        setFont(TemaInterfaz.fuenteMarca(puntos));
        parpadeo = new Timer(650, e -> {
            cursorVisible = !cursorVisible;
            repaint();
        });
    }

    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public javax.accessibility.AccessibleRole getAccessibleRole() {
                    return javax.accessibility.AccessibleRole.LABEL;
                }
            };
            accessibleContext.setAccessibleName("Códice");
        }
        return accessibleContext;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        parpadeo.start();
    }

    @Override
    public void removeNotify() {
        parpadeo.stop();
        super.removeNotify();
    }

    private int anchoCelda(FontMetrics metricas) {
        return metricas.charWidth('m');
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metricas = getFontMetrics(getFont());
        return new Dimension(anchoCelda(metricas) * (NOMBRE.length() + 1) + 4, metricas.getHeight() + 6);
    }

    /** Sin esto un BoxLayout lo encoge a 1×1 cuando falta alto: el logotipo no se aplasta ni se estira. */
    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(getFont());
            FontMetrics metricas = g2.getFontMetrics();
            int celda = anchoCelda(metricas);
            int base = metricas.getAscent() + 3;
            for (int i = 0; i < NOMBRE.length(); i++) {
                g2.setColor(i == ACENTUADA ? TemaInterfaz.ACENTO : TemaInterfaz.TEXTO);
                g2.drawString(String.valueOf(NOMBRE.charAt(i)), 2 + i * celda, base);
            }
            if (cursorVisible) {
                g2.setColor(TemaInterfaz.ACENTO);
                int alto = (int) (puntos * 0.78);
                g2.fillRect(2 + NOMBRE.length() * celda + celda / 5, base - alto + 1, Math.max(4, celda * 3 / 5), alto);
            }
        } finally {
            g2.dispose();
        }
    }
}
