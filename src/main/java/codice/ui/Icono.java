package codice.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * El ícono de Códice: un códice antiguo abierto que ilumina la noche, y sobre él flota la «ó» rosa de la
 * marca, como un pequeño espíritu que sale de las páginas. Épico por la luz y el tomo; tierno por las formas
 * redondas y el brillo cálido. Se dibuja con código en una cuadrícula de 1024 (la de los íconos de macOS).
 *
 * <p>Para regenerar los PNG y el .icns: {@code herramientas/icono.sh}.
 */
final class Icono {
    private static final Color ROSA = new Color(0xFF7FB0);
    private static final Color CORAL = new Color(0xFF8A6B);
    private static final Color CREMA = new Color(0xFFF4E6);
    private static final Color ORO = new Color(0xF2C27E);
    private static final Color CIRUELA = new Color(0x4B1740);

    private Icono() {
    }

    /** El ícono listo: el PNG que viene en el jar, o dibujado en el momento si faltara. */
    static BufferedImage cargar(int lado) {
        try (InputStream entrada = Icono.class.getResourceAsStream("/codice/icono-512.png")) {
            if (entrada != null) {
                BufferedImage png = ImageIO.read(entrada);
                return lado == png.getWidth() ? png : reducir(png, lado);
            }
        } catch (IOException e) {
            // Se dibuja abajo.
        }
        return dibujar(lado);
    }

    static BufferedImage dibujar(int lado) {
        BufferedImage grande = dibujar1024();
        return lado == 1024 ? grande : reducir(grande, lado);
    }

    // ---------------------------------------------------------------- composición

    private static BufferedImage dibujar1024() {
        int n = 1024;
        BufferedImage lienzo = nueva(n);
        Graphics2D g = pincel(lienzo);
        Shape cuerpo = squircle(512, 512, 412, 5.0);

        // Sombra bajo el cuerpo, como los íconos de macOS.
        BufferedImage sombra = nueva(n);
        Graphics2D gs = pincel(sombra);
        gs.setColor(new Color(0, 0, 0, 120));
        gs.fill(AffineTransform.getTranslateInstance(0, 14).createTransformedShape(cuerpo));
        gs.dispose();
        g.drawImage(desenfocar(sombra, 18), 0, 0, null);

        // Cielo: noche profunda con una aurora cálida que nace del libro.
        g.setClip(cuerpo);
        g.setPaint(new LinearGradientPaint(0, 100, 0, 924, new float[] {0f, 0.55f, 1f},
                new Color[] {new Color(0x1C1438), new Color(0x150E28), new Color(0x0C0816)}));
        g.fill(cuerpo);
        g.setPaint(new RadialGradientPaint(512, 860, 600, new float[] {0f, 0.45f, 1f},
                new Color[] {new Color(255, 120, 160, 150), new Color(170, 80, 200, 60), new Color(80, 40, 160, 0)}));
        g.fill(cuerpo);
        g.setPaint(new RadialGradientPaint(250, 210, 420, new float[] {0f, 1f},
                new Color[] {new Color(120, 95, 255, 55), new Color(120, 95, 255, 0)}));
        g.fill(cuerpo);
        estrellas(g);

        // Rayos de luz que salen de las páginas.
        BufferedImage rayos = nueva(n);
        Graphics2D gr = pincel(rayos);
        double[][] abanico = {{150, 120}, {270, 90}, {390, 70}, {634, 70}, {754, 90}, {874, 120}};
        for (double[] r : abanico) {
            Path2D rayo = new Path2D.Double();
            rayo.moveTo(512, 660);
            rayo.lineTo(r[0] - 34, r[1]);
            rayo.lineTo(r[0] + 34, r[1]);
            rayo.closePath();
            gr.setPaint(new GradientPaint(512, 660, new Color(255, 214, 170, 70), (float) r[0], (float) r[1],
                    new Color(255, 214, 170, 0)));
            gr.fill(rayo);
        }
        gr.dispose();
        g.drawImage(desenfocar(rayos, 10), 0, 0, null);

        libro(g);

        // Resplandor del libro hacia arriba.
        BufferedImage luz = nueva(n);
        Graphics2D gl = pincel(luz);
        gl.setColor(new Color(255, 205, 160, 200));
        gl.fill(new Ellipse2D.Double(330, 560, 364, 150));
        gl.dispose();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
        g.drawImage(desenfocar(luz, 46), 0, 0, null);
        g.setComposite(AlphaComposite.SrcOver);

        espiritu(g);
        destello(g, 706, 262, 30, new Color(255, 246, 230));
        destello(g, 300, 318, 18, new Color(255, 236, 246, 220));
        destello(g, 786, 520, 13, new Color(255, 226, 200, 200));
        destello(g, 236, 520, 10, new Color(220, 210, 255, 180));

        // Brillo de vidrio arriba y un filo de luz en el borde.
        g.setPaint(new GradientPaint(0, 100, new Color(255, 255, 255, 30), 0, 420, new Color(255, 255, 255, 0)));
        g.fill(cuerpo);
        g.setClip(null);
        g.setColor(new Color(255, 255, 255, 34));
        g.setStroke(new BasicStroke(3f));
        g.draw(squircle(512, 512, 410.5, 5.0));
        g.dispose();
        return lienzo;
    }

    /** El tomo: tapas de cuero ciruela con borde dorado, pilas de hojas y páginas con líneas de código. */
    private static void libro(Graphics2D g) {
        Shape tapaIzq = pagina(-1, 226, 616, 790, 818, 16);
        Shape tapaDer = pagina(1, 226, 616, 790, 818, 16);
        g.setPaint(new GradientPaint(0, 600, new Color(0x6A2257), 0, 830, CIRUELA));
        g.fill(tapaIzq);
        g.fill(tapaDer);
        g.setColor(ORO);
        g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(tapaIzq);
        g.draw(tapaDer);

        // Hojas apiladas: el grosor de un libro con historia.
        for (int capa = 3; capa >= 1; capa--) {
            Color borde = new Color(0xE8CDB4).darker();
            g.setColor(capa == 1 ? new Color(0xEBD3BD) : new Color(borde.getRed(), borde.getGreen(), borde.getBlue(), 255));
            int y = capa * 7;
            g.fill(pagina(-1, 246, 610 + y, 776 + y, 796 + y, 0));
            g.fill(pagina(1, 246, 610 + y, 776 + y, 796 + y, 0));
        }

        Shape izq = pagina(-1, 246, 606, 772, 790, 0);
        Shape der = pagina(1, 246, 606, 772, 790, 0);
        for (Shape p : new Shape[] {izq, der}) {
            g.setPaint(new GradientPaint(0, 590, CREMA, 0, 790, new Color(0xF4DCC6)));
            g.fill(p);
        }
        // Sombra suave en el lomo.
        g.setPaint(new GradientPaint(470, 0, new Color(150, 90, 80, 0), 512, 0, new Color(150, 90, 80, 90), true));
        Shape clipPrevio = g.getClip();
        g.clip(new RoundRectangle2D.Double(430, 600, 164, 210, 0, 0));
        g.fill(izq);
        g.fill(der);
        g.setClip(clipPrevio);

        // Líneas de código en las páginas.
        Color[] tintas = {new Color(0xFF8FA3), new Color(0xA98BFF), new Color(0x6FCFB2), new Color(0xD3B8A6),
                new Color(0xFFB27A)};
        Random azar = new Random(11);
        for (int lado = -1; lado <= 1; lado += 2) {
            Shape pag = lado < 0 ? izq : der;
            Shape antes = g.getClip();
            g.clip(pag);
            for (int fila = 0; fila < 5; fila++) {
                double y = 660 + fila * 22;
                double sangria = (fila == 1 || fila == 3) ? 22 : 0;
                double x = lado < 0 ? 290 + sangria : 548 + sangria;
                double resto = 168 - sangria;
                while (resto > 20) {
                    double largo = Math.min(resto, 26 + azar.nextInt(54));
                    g.setColor(tintas[azar.nextInt(tintas.length)]);
                    // Las páginas se curvan: las líneas bajan un poco hacia el lomo.
                    double inclinacion = lado < 0 ? (x - 290) * 0.06 : (548 + 168 - x) * 0.06;
                    g.fill(new RoundRectangle2D.Double(x, y + inclinacion - 5, largo, 10, 10, 10));
                    x += largo + 10;
                    resto -= largo + 10;
                }
            }
            g.setClip(antes);
        }
        // Lomo.
        g.setColor(new Color(160, 110, 100, 120));
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(512, 642, 512, 806));
    }

    /**
     * Una página abierta. {@code lado} -1 es la izquierda. La orilla de arriba se levanta hacia afuera y la de
     * abajo se curva hacia el lomo, como un libro apoyado.
     */
    private static Shape pagina(int lado, double afuera, double arribaAfuera, double abajoAfuera, double abajoLomo,
                                double margen) {
        double lomoArriba = arribaAfuera + 38;
        double xa = 512 + lado * (512 - afuera + margen);
        Path2D p = new Path2D.Double();
        p.moveTo(512, lomoArriba - margen * 0.5);
        p.curveTo(512 + lado * 70, lomoArriba - 40 - margen, 512 + lado * 190, arribaAfuera - 34 - margen,
                xa, arribaAfuera - margen);
        p.lineTo(xa + lado * 6, abajoAfuera + margen);
        p.curveTo(512 + lado * 180, abajoAfuera - 22 + margen, 512 + lado * 70, abajoLomo - 30 + margen,
                512, abajoLomo + margen);
        p.closePath();
        return p;
    }

    /** La «ó» de la marca: un aro redondo y brillante con su tilde, flotando sobre el libro. */
    private static void espiritu(Graphics2D g) {
        double cx = 512;
        double cy = 392;
        double r = 124;
        Ellipse2D aro = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        Line2D tilde = new Line2D.Double(574, 194, 616, 146);

        // Halo que respira detrás.
        BufferedImage halo = nueva(1024);
        Graphics2D gh = pincel(halo);
        gh.setColor(new Color(255, 120, 170, 230));
        gh.setStroke(new BasicStroke(84f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        gh.draw(aro);
        gh.setStroke(new BasicStroke(60f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        gh.draw(tilde);
        gh.dispose();
        g.drawImage(desenfocar(halo, 38), 0, 0, null);

        LinearGradientPaint degradado = new LinearGradientPaint(0, (float) (cy - r - 140), 0, (float) (cy + r + 40),
                new float[] {0f, 0.45f, 1f}, new Color[] {new Color(0xFFC6DD), ROSA, CORAL});
        g.setPaint(degradado);
        g.setStroke(new BasicStroke(66f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(aro);
        g.setStroke(new BasicStroke(50f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(tilde);

        // Brillos de caramelo: lo que lo hace tierno.
        g.setColor(new Color(255, 255, 255, 170));
        g.setStroke(new BasicStroke(14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Arc2D.Double(cx - r - 8, cy - r - 8, 2 * r + 16, 2 * r + 16, 112, 54,
                java.awt.geom.Arc2D.OPEN));
        g.setColor(new Color(255, 255, 255, 140));
        g.fill(new Ellipse2D.Double(604, 140, 12, 12));
        // La luz del libro tiñe de tibio el borde de abajo del aro.
        g.setPaint(new GradientPaint(0, (float) (cy + r * 0.1), new Color(255, 214, 170, 0), 0, (float) (cy + r + 33),
                new Color(255, 214, 170, 110)));
        g.setStroke(new BasicStroke(66f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(aro);
    }

    private static void estrellas(Graphics2D g) {
        Random azar = new Random(2026);
        for (int i = 0; i < 46; i++) {
            double x = 130 + azar.nextDouble() * 764;
            double y = 120 + azar.nextDouble() * 430;
            if (Math.hypot(x - 512, y - 392) < 200) {
                continue;
            }
            double radio = 1.6 + azar.nextDouble() * 3.4;
            g.setColor(new Color(255, 245, 235, 70 + azar.nextInt(150)));
            g.fill(new Ellipse2D.Double(x - radio, y - radio, radio * 2, radio * 2));
        }
    }

    private static void destello(Graphics2D g, double cx, double cy, double r, Color color) {
        Path2D p = new Path2D.Double();
        double c = r * 0.18;
        p.moveTo(cx, cy - r);
        p.quadTo(cx + c, cy - c, cx + r, cy);
        p.quadTo(cx + c, cy + c, cx, cy + r);
        p.quadTo(cx - c, cy + c, cx - r, cy);
        p.quadTo(cx - c, cy - c, cx, cy - r);
        p.closePath();
        g.setPaint(new RadialGradientPaint((float) cx, (float) cy, (float) (r * 2.2), new float[] {0f, 1f},
                new Color[] {new Color(color.getRed(), color.getGreen(), color.getBlue(), 90),
                        new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(cx - r * 2.2, cy - r * 2.2, r * 4.4, r * 4.4));
        g.setColor(color);
        g.fill(p);
    }

    // ---------------------------------------------------------------- utilidades de dibujo

    /** El «squircle» de macOS: una superelipse, más suave que un rectángulo redondeado. */
    static Shape squircle(double cx, double cy, double radio, double exponente) {
        Path2D p = new Path2D.Double();
        int pasos = 360;
        for (int i = 0; i <= pasos; i++) {
            double t = 2 * Math.PI * i / pasos;
            double cos = Math.cos(t);
            double sin = Math.sin(t);
            double x = cx + radio * Math.signum(cos) * Math.pow(Math.abs(cos), 2 / exponente);
            double y = cy + radio * Math.signum(sin) * Math.pow(Math.abs(sin), 2 / exponente);
            if (i == 0) {
                p.moveTo(x, y);
            } else {
                p.lineTo(x, y);
            }
        }
        p.closePath();
        return p;
    }

    private static BufferedImage nueva(int lado) {
        return new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    private static Graphics2D pincel(BufferedImage imagen) {
        Graphics2D g = imagen.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        return g;
    }

    /** Desenfoque gaussiano aproximado con tres pasadas de caja (rápido incluso a 1024). */
    static BufferedImage desenfocar(BufferedImage origen, int radio) {
        int w = origen.getWidth();
        int h = origen.getHeight();
        int[] a = origen.getRGB(0, 0, w, h, null, 0, w);
        // Se trabaja con alfa premultiplicado para que los bordes no se ensucien.
        float[][] canales = new float[4][w * h];
        for (int i = 0; i < a.length; i++) {
            float alfa = (a[i] >>> 24) / 255f;
            canales[0][i] = alfa;
            canales[1][i] = ((a[i] >> 16) & 255) * alfa;
            canales[2][i] = ((a[i] >> 8) & 255) * alfa;
            canales[3][i] = (a[i] & 255) * alfa;
        }
        int r = Math.max(1, radio / 2);
        for (float[] c : canales) {
            for (int pasada = 0; pasada < 3; pasada++) {
                caja(c, w, h, r, true);
                caja(c, w, h, r, false);
            }
        }
        BufferedImage salida = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] b = new int[w * h];
        for (int i = 0; i < b.length; i++) {
            float alfa = canales[0][i];
            if (alfa <= 0.0001f) {
                continue;
            }
            int ra = Math.min(255, Math.round(alfa * 255));
            int rr = Math.min(255, Math.round(canales[1][i] / alfa));
            int gg = Math.min(255, Math.round(canales[2][i] / alfa));
            int bb = Math.min(255, Math.round(canales[3][i] / alfa));
            b[i] = (ra << 24) | (rr << 16) | (gg << 8) | bb;
        }
        salida.setRGB(0, 0, w, h, b, 0, w);
        return salida;
    }

    private static void caja(float[] c, int w, int h, int r, boolean horizontal) {
        int largo = horizontal ? w : h;
        int lineas = horizontal ? h : w;
        float[] fila = new float[largo];
        float escala = 1f / (2 * r + 1);
        for (int l = 0; l < lineas; l++) {
            for (int i = 0; i < largo; i++) {
                fila[i] = c[horizontal ? l * w + i : i * w + l];
            }
            float suma = 0;
            for (int i = -r; i <= r; i++) {
                suma += fila[Math.max(0, Math.min(largo - 1, i))];
            }
            for (int i = 0; i < largo; i++) {
                c[horizontal ? l * w + i : i * w + l] = suma * escala;
                suma += fila[Math.min(largo - 1, i + r + 1)] - fila[Math.max(0, i - r)];
            }
        }
    }

    /** Reduce a la mitad una y otra vez: así los tamaños chicos quedan nítidos y sin dientes. */
    static BufferedImage reducir(BufferedImage origen, int lado) {
        BufferedImage actual = origen;
        int ancho = origen.getWidth();
        while (ancho / 2 >= lado) {
            ancho /= 2;
            actual = escalar(actual, ancho);
        }
        return ancho == lado ? actual : escalar(actual, lado);
    }

    private static BufferedImage escalar(BufferedImage origen, int lado) {
        BufferedImage salida = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = salida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(origen, 0, 0, lado, lado, null);
        g.dispose();
        return salida;
    }

    /** Exporta el iconset de macOS y el PNG del jar: {@code java -cp … codice.ui.Icono <carpeta>}. */
    public static void main(String[] args) throws IOException {
        File carpeta = new File(args.length > 0 ? args[0] : "icono");
        File iconset = new File(carpeta, "Codice.iconset");
        iconset.mkdirs();
        BufferedImage base = dibujar1024();
        ImageIO.write(base, "png", new File(carpeta, "icono-1024.png"));
        ImageIO.write(reducir(base, 512), "png", new File(carpeta, "icono-512.png"));
        for (int lado : new int[] {16, 32, 128, 256, 512}) {
            ImageIO.write(reducir(base, lado), "png", new File(iconset, "icon_" + lado + "x" + lado + ".png"));
            ImageIO.write(reducir(base, lado * 2), "png", new File(iconset, "icon_" + lado + "x" + lado + "@2x.png"));
        }
    }
}
