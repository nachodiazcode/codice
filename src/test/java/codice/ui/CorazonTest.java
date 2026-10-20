package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class CorazonTest {
    private static BufferedImage pintar(Corazon c) {
        Dimension d = c.getPreferredSize();
        c.setSize(d);
        BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        c.paint(g);
        g.dispose();
        return img;
    }

    private static int tinta(BufferedImage img) {
        int n = 0;
        for (int x = 0; x < img.getWidth(); x++) {
            for (int y = 0; y < img.getHeight(); y++) {
                if ((img.getRGB(x, y) >>> 24) != 0) {
                    n++;
                }
            }
        }
        return n;
    }

    @Test
    void sePintaYTieneNombreParaLectoresDePantalla() {
        Corazon c = new Corazon();
        assertTrue(tinta(pintar(c)) > 40, "el corazón debe verse");
        assertEquals("Apoyar a Códice", c.getAccessibleContext().getAccessibleName());
        assertEquals("Apoyar a Códice", c.getToolTipText());
        assertTrue(!c.isFocusable(), "no debe quitarle el foco al editor");
    }

    @Test
    void tocarloAvisa() {
        Corazon c = new Corazon();
        AtomicInteger veces = new AtomicInteger();
        c.alTocar(veces::incrementAndGet);
        MouseEvent e = new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, 5, 5, 1, false);
        for (java.awt.event.MouseListener l : c.getMouseListeners()) {
            l.mouseClicked(e);
        }
        assertEquals(1, veces.get());
    }

    @Test
    void mezclarColoresEntreDosExtremos() {
        assertEquals(new Color(100, 100, 100), Corazon.mezclar(Color.BLACK, new Color(200, 200, 200), 0.5));
        assertEquals(Color.BLACK, Corazon.mezclar(Color.BLACK, Color.WHITE, -3));
        assertEquals(Color.WHITE, Corazon.mezclar(Color.BLACK, Color.WHITE, 9));
        assertNotEquals(Color.BLACK, Corazon.mezclar(Color.BLACK, Color.WHITE, 0.2));
    }
}
