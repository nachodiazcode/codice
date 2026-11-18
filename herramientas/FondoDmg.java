import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * El fondo de la ventana del DMG (660 × 420, y su versión @2x). La misma noche del ícono: aurora, estrellas,
 * la marca arriba y una flecha de puntitos que invita a arrastrar Códice a Aplicaciones.
 *
 * <p>Uso: {@code java herramientas/FondoDmg.java <carpeta-de-fuentes> <salida-sin-extension>}
 * — deja salida.png y salida@2x.png. Lo llama herramientas/empaquetar-mac.sh.
 */
public class FondoDmg {
    static final int ANCHO = 660;
    static final int ALTO = 420;
    /** Centros de los íconos en la ventana (los mismos que pone el script de Finder). */
    static final int APP_X = 170;
    static final int APPS_X = 490;
    static final int ICONOS_Y = 196;

    static final Color BLANCO = Color.WHITE;
    static final Color ROSA = new Color(0xFF7FB0);
    static final Color CORAL = new Color(0xFF8A6B);

    public static void main(String[] args) throws Exception {
        File fuentes = new File(args[0]);
        Font mono = Font.createFont(Font.TRUETYPE_FONT, new File(fuentes, "CodiceMono-Bold.ttf"));
        Font script = Font.createFont(Font.TRUETYPE_FONT, new File(fuentes, "CodiceScript-Regular.ttf"));
        for (int escala : new int[] {1, 2}) {
            BufferedImage img = dibujar(escala, mono, script);
            ImageIO.write(img, "png", new File(args[1] + (escala == 2 ? "@2x" : "") + ".png"));
        }
    }

    static BufferedImage dibujar(int escala, Font mono, Font script) {
        BufferedImage img = new BufferedImage(ANCHO * escala, ALTO * escala, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(escala, escala);

        // Noche con aurora, como el ícono.
        g.setPaint(new LinearGradientPaint(0, 0, 0, ALTO, new float[] {0f, 0.6f, 1f},
                new Color[] {new Color(0x1C1438), new Color(0x140D27), new Color(0x0C0816)}));
        g.fillRect(0, 0, ANCHO, ALTO);
        g.setPaint(new RadialGradientPaint(ANCHO / 2f, ALTO + 40, 420, new float[] {0f, 0.5f, 1f},
                new Color[] {new Color(255, 120, 160, 120), new Color(170, 80, 200, 45), new Color(80, 40, 160, 0)}));
        g.fillRect(0, 0, ANCHO, ALTO);
        g.setPaint(new RadialGradientPaint(90, 40, 300, new float[] {0f, 1f},
                new Color[] {new Color(120, 95, 255, 50), new Color(120, 95, 255, 0)}));
        g.fillRect(0, 0, ANCHO, ALTO);
        Random azar = new Random(7);
        for (int i = 0; i < 70; i++) {
            double x = azar.nextDouble() * ANCHO;
            double y = azar.nextDouble() * ALTO * 0.8;
            if (Math.hypot(x - APP_X, y - ICONOS_Y) < 90 || Math.hypot(x - APPS_X, y - ICONOS_Y) < 90) {
                continue;
            }
            double r = 0.6 + azar.nextDouble() * 1.4;
            g.setColor(new Color(255, 245, 235, 50 + azar.nextInt(140)));
            g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        }

        // La marca: «códice» con la ó rosa y el cursor.
        Font marca = mono.deriveFont(30f);
        g.setFont(marca);
        FontMetrics fm = g.getFontMetrics();
        String[] partes = {"c", "ó", "dice"};
        int total = fm.stringWidth("códice") + 14;
        int x = (ANCHO - total) / 2;
        int y = 62;
        for (String p : partes) {
            g.setColor(p.equals("ó") ? ROSA : BLANCO);
            g.drawString(p, x, y);
            x += fm.stringWidth(p);
        }
        g.setColor(ROSA);
        g.fillRoundRect(x + 4, y - fm.getAscent() + 8, 9, fm.getAscent() - 6, 3, 3);
        g.setFont(script.deriveFont(13f));
        centrado(g, "editor de código en español", 84, BLANCO);

        // Flecha de puntitos, de la app a Aplicaciones, con un destello en lo alto.
        CubicCurve2D curva = new CubicCurve2D.Double(APP_X + 78, ICONOS_Y + 4, APP_X + 130, ICONOS_Y - 54,
                APPS_X - 130, ICONOS_Y - 54, APPS_X - 86, ICONOS_Y + 2);
        int puntos = 15;
        for (int i = 0; i <= puntos; i++) {
            double t = i / (double) puntos;
            Point2D p = punto(curva, t);
            double r = 2.2 + 1.6 * Math.sin(Math.PI * t);
            Color c = mezclar(ROSA, CORAL, t);
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (120 + 135 * t)));
            g.fill(new Ellipse2D.Double(p.getX() - r, p.getY() - r, 2 * r, 2 * r));
        }
        // Punta redondeada.
        Point2D fin = punto(curva, 1);
        Point2D antes = punto(curva, 0.93);
        double ang = Math.atan2(fin.getY() - antes.getY(), fin.getX() - antes.getX());
        Path2D punta = new Path2D.Double();
        punta.moveTo(fin.getX() + Math.cos(ang - 2.5) * 13, fin.getY() + Math.sin(ang - 2.5) * 13);
        punta.lineTo(fin.getX() + Math.cos(ang) * 3, fin.getY() + Math.sin(ang) * 3);
        punta.lineTo(fin.getX() + Math.cos(ang + 2.5) * 13, fin.getY() + Math.sin(ang + 2.5) * 13);
        g.setColor(CORAL);
        g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(punta);
        Point2D cima = punto(curva, 0.5);
        destello(g, cima.getX(), cima.getY() - 20, 9, new Color(255, 240, 225));
        destello(g, cima.getX() + 20, cima.getY() - 6, 4.5, new Color(255, 220, 235, 200));

        // Instrucciones.
        g.setFont(script.deriveFont(19f));
        centrado(g, "Arrastra Códice a Aplicaciones", 334, BLANCO);
        g.setFont(script.deriveFont(12f));
        centrado(g, "La primera vez: clic derecho sobre Códice → Abrir", 362, BLANCO);

        // El nombre del acceso a Aplicaciones va pintado en blanco: el Finder dibuja los nombres en negro
        // sobre fondos con imagen, así que en el disco ese acceso se llama « » y no muestra el suyo.
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.setColor(BLANCO);
        String apps = "Aplicaciones";
        g.drawString(apps, APPS_X - g.getFontMetrics().stringWidth(apps) / 2f, ICONOS_Y + 80);
        g.setComposite(AlphaComposite.SrcOver);
        g.dispose();
        return img;
    }

    static void centrado(Graphics2D g, String texto, int y, Color color) {
        g.setColor(color);
        g.drawString(texto, (ANCHO - g.getFontMetrics().stringWidth(texto)) / 2f, y);
    }

    static Point2D punto(CubicCurve2D c, double t) {
        double u = 1 - t;
        double x = u * u * u * c.getX1() + 3 * u * u * t * c.getCtrlX1() + 3 * u * t * t * c.getCtrlX2() + t * t * t * c.getX2();
        double y = u * u * u * c.getY1() + 3 * u * u * t * c.getCtrlY1() + 3 * u * t * t * c.getCtrlY2() + t * t * t * c.getY2();
        return new Point2D.Double(x, y);
    }

    static Color mezclar(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static void destello(Graphics2D g, double cx, double cy, double r, Color color) {
        g.setPaint(new RadialGradientPaint((float) cx, (float) cy, (float) (r * 2.4), new float[] {0f, 1f},
                new Color[] {new Color(color.getRed(), color.getGreen(), color.getBlue(), 90),
                        new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(cx - r * 2.4, cy - r * 2.4, r * 4.8, r * 4.8));
        Path2D p = new Path2D.Double();
        double c = r * 0.18;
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
