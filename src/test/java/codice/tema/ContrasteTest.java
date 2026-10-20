package codice.tema;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cada tema se tiene que poder leer: contraste WCAG de 4.5 para texto y 3 para lo secundario. */
class ContrasteTest {
    @Test
    void todosLosTemasSeLeenBien() {
        List<String> malos = new ArrayList<>();
        for (Paleta p : Paleta.TODAS) {
            revisar(malos, p, "texto/editor", p.texto(), p.editor(), 4.5);
            revisar(malos, p, "texto/fondo", p.texto(), p.fondo(), 4.5);
            revisar(malos, p, "texto/elevado", p.texto(), p.elevado(), 4.5);
            revisar(malos, p, "texto/marca", p.texto(), p.marca(), 4.5);
            revisar(malos, p, "texto/seleccion", p.texto(), p.seleccion(), 4.5);
            revisar(malos, p, "tenue/fondo", p.tenue(), p.fondo(), 3);
            revisar(malos, p, "acento/fondo", p.acento(), p.fondo(), 3);
            revisar(malos, p, "comentario/editor", p.comentario(), p.editor(), 3);
            for (Color c : new Color[] {p.clave(), p.clave2(), p.cadena(), p.numero(), p.funcion(), p.tipo()}) {
                revisar(malos, p, "código/editor #" + Integer.toHexString(c.getRGB() & 0xFFFFFF), c, p.editor(), 4.5);
            }
        }
        assertTrue(malos.isEmpty(), "Poco contraste: " + malos);
    }

    private static void revisar(List<String> malos, Paleta p, String que, Color a, Color b, double minimo) {
        double r = contraste(a, b);
        if (r < minimo) {
            malos.add(p.id() + " " + que + " = " + String.format("%.2f", r));
        }
    }

    static double contraste(Color a, Color b) {
        double la = luz(a);
        double lb = luz(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luz(Color c) {
        return 0.2126 * canal(c.getRed()) + 0.7152 * canal(c.getGreen()) + 0.0722 * canal(c.getBlue());
    }

    private static double canal(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
