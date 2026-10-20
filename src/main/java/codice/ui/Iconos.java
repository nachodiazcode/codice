package codice.ui;

import codice.TemaInterfaz;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.swing.ImageIcon;

final class Iconos {
    private static final ImageIcon CARPETA = carpeta();
    private static final Map<Color, ImageIcon> ARCHIVOS = new HashMap<>();

    private Iconos() {
    }

    static ImageIcon carpeta() {
        if (CARPETA != null) {
            return CARPETA;
        }
        BufferedImage imagen = nueva();
        Graphics2D g = imagen.createGraphics();
        suavizar(g);
        g.setColor(TemaInterfaz.ACENTO);
        g.fillRoundRect(1, 5, 14, 9, 3, 3);
        g.fillRoundRect(1, 3, 7, 4, 2, 2);
        g.dispose();
        return new ImageIcon(imagen);
    }

    static ImageIcon archivo(String nombre) {
        Color tinta = tinta(nombre);
        return ARCHIVOS.computeIfAbsent(tinta, Iconos::hoja);
    }

    private static ImageIcon hoja(Color tinta) {
        BufferedImage imagen = nueva();
        Graphics2D g = imagen.createGraphics();
        suavizar(g);
        g.setColor(tinta);
        g.fillRoundRect(3, 1, 10, 14, 2, 2);
        g.setColor(TemaInterfaz.FONDO);
        g.fillPolygon(new int[] {9, 13, 9}, new int[] {1, 1, 5}, 3);
        g.setColor(tinta);
        g.setStroke(new BasicStroke(1f));
        g.drawLine(9, 1, 9, 5);
        g.drawLine(9, 5, 13, 5);
        g.dispose();
        return new ImageIcon(imagen);
    }

    private static Color tinta(String nombre) {
        String n = nombre == null ? "" : nombre.toLowerCase(Locale.ROOT);
        if (n.endsWith(".js") || n.endsWith(".mjs") || n.endsWith(".cjs") || n.endsWith(".jsx")) {
            return new Color(0xD6C48A);
        }
        if (n.endsWith(".ts") || n.endsWith(".tsx")) {
            return new Color(0x8FC8C2);
        }
        if (n.endsWith(".vue")) {
            return new Color(0x8FBF8A);
        }
        if (n.endsWith(".svelte") || n.endsWith(".html") || n.endsWith(".htm") || n.endsWith(".java")) {
            return new Color(0xE3896C);
        }
        if (n.endsWith(".css") || n.endsWith(".scss") || n.endsWith(".sass") || n.endsWith(".less")) {
            return new Color(0xC9A6E0);
        }
        if (n.endsWith(".php") || n.endsWith(".phtml")) {
            return new Color(0xA89FD6);
        }
        return TemaInterfaz.TENUE;
    }

    private static BufferedImage nueva() {
        return new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
    }

    private static void suavizar(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }
}
