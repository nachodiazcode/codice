package codice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import org.junit.jupiter.api.Test;

class TipografiaTest {
    private static double ancho(Font f, String texto) {
        return f.getStringBounds(texto, new FontRenderContext(new AffineTransform(), true, true)).getWidth();
    }

    @Test
    void laTipografiaOficialEsCodiceMono() {
        Font normal = TemaInterfaz.fuenteEditor(14);
        Font cursiva = TemaInterfaz.fuenteCursiva(14);
        Font marca = TemaInterfaz.fuenteMarca(14);
        assertEquals("Codice Mono", normal.getFamily());
        assertEquals("Codice Mono", cursiva.getFamily());
        assertEquals("Codice Mono", marca.getFamily());
        assertTrue(marca.getFontName().contains("Bold"), marca.getFontName());
        assertTrue(cursiva.getFontName().contains("Italic"), cursiva.getFontName());
        assertEquals(14f, normal.getSize2D());
    }

    @Test
    void esMonoespaciadaYSabeEscribirEnEspanol() {
        Font f = TemaInterfaz.fuenteEditor(20);
        double m = ancho(f, "m");
        for (String letra : new String[] {"i", "w", "a", "0", "7", "9", "ó", "ñ", "¿"}) {
            assertEquals(m, ancho(f, letra), 0.01, letra);
            assertTrue(f.canDisplay(letra.charAt(0)), letra);
        }
    }

    @Test
    void conservaLasLigadurasDeLosSimbolos() {
        Font f = TemaInterfaz.fuenteEditor(20);
        double celda = ancho(f, "m");
        // Una ligadura ocupa lo mismo que sus letras: dos o tres celdas exactas.
        assertEquals(celda * 3, ancho(f, "==="), 0.5);
        assertEquals(celda * 2, ancho(f, "=>"), 0.5);
    }

    @Test
    void laTipografiaSePuedeAlternarEntreMonoYScript() {
        try {
            TemaInterfaz.tipografia("script");
            assertEquals("Codice Script", TemaInterfaz.fuenteEditor(14).getFamily());
            assertTrue(TemaInterfaz.fuenteCursiva(14).getFontName().contains("Italic"));
            assertEquals("Codice Mono", TemaInterfaz.fuenteMono(14).getFamily());
            assertEquals("Codice Mono", TemaInterfaz.fuenteMarca(14).getFamily());
            TemaInterfaz.tipografia("mono");
            assertEquals("Codice Mono", TemaInterfaz.fuenteEditor(14).getFamily());
            TemaInterfaz.tipografia("cualquier cosa");
            assertEquals("mono", TemaInterfaz.tipografia());
        } finally {
            TemaInterfaz.tipografia("mono");
        }
    }

    @Test
    void ningunaLetraDeMonoInvadeLaCeldaDelVecino() {
        String letras = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789áéíóúüñÁÉÍÓÚÑ¿¡(){}[]<>=!&|";
        Font f = TemaInterfaz.fuenteMono(100);
        double celda = ancho(f, "m");
        for (char c : letras.toCharArray()) {
            assertEquals(celda, ancho(f, String.valueOf(c)), 0.01, "Mono " + c);
            java.awt.geom.Rectangle2D caja = f.createGlyphVector(
                    new FontRenderContext(new AffineTransform(), true, true), String.valueOf(c)).getVisualBounds();
            assertTrue(caja.getMinX() >= -6 && caja.getMaxX() <= celda + 6,
                    "Mono " + c + " se sale de su celda: " + caja.getMinX() + ".." + caja.getMaxX());
        }
    }

    @Test
    void ScriptTambienEsMonoespaciada() {
        try {
            TemaInterfaz.tipografia("script");
            Font f = TemaInterfaz.fuenteEditor(100);
            double celda = ancho(f, "m");
            for (char c : "abcdefghijklmnopqrstuvwxyz0123456789áéíóúñ".toCharArray()) {
                assertEquals(celda, ancho(f, String.valueOf(c)), 0.01, "Script " + c);
            }
        } finally {
            TemaInterfaz.tipografia("mono");
        }
    }
}
