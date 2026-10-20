package codice.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * El ícono de Códice: un computador retro chiquito con cara de neón. Se dibuja con código,
 * así queda nítido en cualquier tamaño y no hace falta un archivo de imagen.
 */
final class Icono {
    private static final Color TINTA = new Color(0x1A1022);
    private static final Color ROSA = new Color(0xFF6FAE);
    private static final Color MENTA = new Color(0x8BFFD0);
    private static final Color MANDARINA = new Color(0xFFA866);
    private static final Color LIMON = new Color(0xEFFF8A);
    private static final Color CELESTE = new Color(0x6FD3FF);
    private static final Color LILA = new Color(0xC6A2FF);

    private Icono() {
    }

    static BufferedImage dibujar(int lado) {
        BufferedImage imagen = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        // Todo se dibuja en una cuadrícula de 1024 y se escala.
        double k = lado / 1024.0;
        g.scale(k, k);

        // Fondo: noche ciruela con un resplandor rosa abajo, como un letrero que ilumina la calle.
        RoundRectangle2D fondo = new RoundRectangle2D.Double(40, 40, 944, 944, 230, 230);
        g.setPaint(new GradientPaint(0, 40, new Color(0x2C1A3C), 0, 984, new Color(0x120B19)));
        g.fill(fondo);
        g.setClip(fondo);
        g.setPaint(new RadialGradientPaint(512, 900, 520,
                new float[] {0f, 1f}, new Color[] {new Color(255, 111, 174, 90), new Color(255, 111, 174, 0)}));
        g.fill(fondo);
        // Rayas de horizonte retro.
        g.setStroke(new BasicStroke(6f));
        for (int i = 0; i < 5; i++) {
            int y = 800 + i * i * 9 + i * 22;
            g.setColor(new Color(198, 162, 255, 70 - i * 10));
            g.drawLine(40, y, 984, y);
        }
        g.setClip(null);

        // Sombra tipo sticker, corrida hacia abajo.
        RoundRectangle2D cuerpo = new RoundRectangle2D.Double(212, 196, 600, 560, 120, 120);
        g.setColor(ROSA);
        g.fill(new RoundRectangle2D.Double(232, 226, 600, 560, 120, 120));

        // Patitas.
        g.setColor(TINTA);
        g.fill(new RoundRectangle2D.Double(300, 720, 120, 90, 50, 50));
        g.fill(new RoundRectangle2D.Double(604, 720, 120, 90, 50, 50));

        // Carcasa crema-lila con borde grueso.
        g.setPaint(new GradientPaint(0, 196, new Color(0xFFF4FB), 0, 756, new Color(0xE6D2F2)));
        g.fill(cuerpo);
        g.setColor(TINTA);
        g.setStroke(new BasicStroke(26f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(cuerpo);

        // Pantalla con resplandor de neón.
        RoundRectangle2D pantalla = new RoundRectangle2D.Double(282, 262, 460, 330, 70, 70);
        for (int i = 6; i >= 1; i--) {
            g.setColor(new Color(255, 111, 174, 26));
            g.setStroke(new BasicStroke(i * 9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(pantalla);
        }
        g.setPaint(new GradientPaint(0, 262, new Color(0x241532), 0, 592, new Color(0x160D1F)));
        g.fill(pantalla);
        g.setColor(TINTA);
        g.setStroke(new BasicStroke(18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(pantalla);
        // Líneas de barrido muy suaves.
        g.setClip(pantalla);
        g.setColor(new Color(255, 255, 255, 12));
        for (int y = 270; y < 592; y += 16) {
            g.fillRect(282, y, 460, 6);
        }
        g.setClip(null);

        // Cara: ojos de menta con brillo, boquita y mejillas.
        cara(g);

        // Franja arcoíris retro bajo la pantalla.
        Color[] franja = {ROSA, MANDARINA, LIMON, MENTA, CELESTE};
        for (int i = 0; i < franja.length; i++) {
            g.setColor(franja[i]);
            g.fill(new RoundRectangle2D.Double(300 + i * 34, 640, 26, 70, 14, 14));
        }
        // Ranura de disquete.
        g.setColor(TINTA);
        g.fill(new RoundRectangle2D.Double(520, 660, 200, 30, 24, 24));
        g.setColor(LILA);
        g.fill(new Ellipse2D.Double(690, 612, 22, 22));

        // Estrellita.
        estrella(g, 828, 196, 70, LIMON);
        estrella(g, 170, 330, 34, MENTA);

        g.dispose();
        return imagen;
    }

    private static void cara(Graphics2D g) {
        // Resplandor detrás de los ojos.
        for (double x : new double[] {420, 604}) {
            g.setPaint(new RadialGradientPaint((float) x, 420f, 70f, new float[] {0f, 1f},
                    new Color[] {new Color(139, 255, 208, 110), new Color(139, 255, 208, 0)}));
            g.fill(new Ellipse2D.Double(x - 70, 350, 140, 140));
            g.setColor(MENTA);
            g.fill(new Ellipse2D.Double(x - 34, 378, 68, 84));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(x - 14, 390, 24, 24));
            g.fill(new Ellipse2D.Double(x + 6, 426, 12, 12));
        }
        // Mejillas.
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.75f));
        g.setColor(ROSA);
        g.fill(new Ellipse2D.Double(330, 470, 74, 40));
        g.fill(new Ellipse2D.Double(620, 470, 74, 40));
        g.setComposite(AlphaComposite.SrcOver);
        // Boquita en «w».
        GeneralPath boca = new GeneralPath();
        boca.moveTo(470, 488);
        boca.quadTo(491, 524, 512, 494);
        boca.quadTo(533, 524, 554, 488);
        g.setColor(ROSA);
        g.setStroke(new BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(boca);
    }

    private static void estrella(Graphics2D g, double cx, double cy, double r, Color color) {
        Path2D p = new Path2D.Double();
        double c = r * 0.22;
        p.moveTo(cx, cy - r);
        p.quadTo(cx + c, cy - c, cx + r, cy);
        p.quadTo(cx + c, cy + c, cx, cy + r);
        p.quadTo(cx - c, cy + c, cx - r, cy);
        p.quadTo(cx - c, cy - c, cx, cy - r);
        p.closePath();
        g.setColor(color);
        g.fill(p);
    }
}
