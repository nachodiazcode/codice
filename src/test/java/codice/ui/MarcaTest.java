package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

class MarcaTest {
    @Test
    void elLogotipoTieneTamanoYSeDibuja() {
        Marca marca = new Marca(48);
        Dimension d = marca.getPreferredSize();
        assertTrue(d.width > 48 * 3 && d.height > 48, d.toString());
        assertEquals(d, marca.getMinimumSize(), "un BoxLayout no debe poder encogerlo");
        assertEquals(d, marca.getMaximumSize());
        marca.setSize(d);
        BufferedImage imagen = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagen.createGraphics();
        marca.paint(g);
        g.dispose();
        boolean pintado = false;
        for (int x = 0; x < d.width && !pintado; x++) {
            for (int y = 0; y < d.height; y++) {
                if ((imagen.getRGB(x, y) >>> 24) != 0) {
                    pintado = true;
                    break;
                }
            }
        }
        assertTrue(pintado, "debe dibujar algo");
        assertEquals("códice", Marca.NOMBRE);
        assertNotEquals("Códice", Marca.NOMBRE);
    }
}
