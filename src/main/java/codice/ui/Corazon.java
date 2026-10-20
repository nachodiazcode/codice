package codice.ui;

import codice.TemaInterfaz;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * El corazón discreto de la barra: apagado y pequeño mientras no lo miras; al pasar el mouse se enciende en
 * naranja y late una vez. Nunca pide nada: solo está ahí.
 */
final class Corazon extends JComponent {
    private static final Path2D FORMA = forma();
    private final Timer animacion;
    private double encendido;
    private double objetivo;
    private double latido;
    private Runnable alTocar = () -> { };

    Corazon() {
        setPreferredSize(new Dimension(24, 20));
        setOpaque(false);
        setFocusable(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Apoyar a Códice");
        animacion = new Timer(16, e -> avanzar());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                objetivo = 1;
                latido = 1;
                animacion.start();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                objetivo = 0;
                animacion.start();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                alTocar.run();
            }
        });
    }

    void alTocar(Runnable accion) {
        alTocar = accion;
    }

    private void avanzar() {
        encendido += (objetivo - encendido) * 0.28;
        latido = Math.max(0, latido - 0.045);
        if (Math.abs(objetivo - encendido) < 0.01 && latido <= 0) {
            encendido = objetivo;
            animacion.stop();
        }
        repaint();
    }

    @Override
    public void removeNotify() {
        animacion.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double lado = Math.min(getWidth(), getHeight()) * 0.62;
            // Un latido: crece un poco con la curva de una campana y vuelve.
            double escala = 1 + 0.16 * encendido + 0.22 * Math.sin(Math.PI * (1 - latido)) * (latido > 0 ? 1 : 0);
            AffineTransform t = new AffineTransform();
            t.translate(getWidth() / 2.0, getHeight() / 2.0);
            t.scale(lado * escala, lado * escala);
            t.translate(-0.5, -0.5);
            g2.setColor(mezclar(TemaInterfaz.TENUE, TemaInterfaz.ACENTO, encendido));
            g2.fill(t.createTransformedShape(FORMA));
        } finally {
            g2.dispose();
        }
    }

    static Color mezclar(Color a, Color b, double k) {
        double x = Math.max(0, Math.min(1, k));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * x),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * x),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * x));
    }

    private static Path2D forma() {
        Path2D p = new Path2D.Double();
        p.moveTo(0.5, 0.92);
        p.curveTo(0.05, 0.60, 0.00, 0.30, 0.22, 0.15);
        p.curveTo(0.36, 0.05, 0.47, 0.14, 0.5, 0.26);
        p.curveTo(0.53, 0.14, 0.64, 0.05, 0.78, 0.15);
        p.curveTo(1.00, 0.30, 0.95, 0.60, 0.5, 0.92);
        p.closePath();
        return p;
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                @Override
                public AccessibleRole getAccessibleRole() {
                    return AccessibleRole.PUSH_BUTTON;
                }
            };
            accessibleContext.setAccessibleName("Apoyar a Códice");
        }
        return accessibleContext;
    }
}
