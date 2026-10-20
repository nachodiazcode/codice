package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Rendimiento.Nivel;
import org.junit.jupiter.api.Test;

class RendimientoTest {
    @Test
    void unArchivoNormalConservaTodo() {
        assertEquals(Nivel.NORMAL, Rendimiento.evaluar("class A {}\n".repeat(500)));
        assertEquals(Nivel.NORMAL, Rendimiento.evaluar(""));
        assertEquals(Nivel.NORMAL, Rendimiento.evaluar((CharSequence) null));
        assertTrue(Nivel.NORMAL.plegado && Nivel.NORMAL.mapa && Nivel.NORMAL.colorear);
    }

    @Test
    void muchasLineasPasanAModoLiviano() {
        String texto = "x\n".repeat(Rendimiento.LIVIANO_LINEAS + 10);
        assertEquals(Nivel.LIVIANO, Rendimiento.evaluar(texto));
        assertFalse(Nivel.LIVIANO.plegado);
        assertFalse(Nivel.LIVIANO.mapa);
        assertTrue(Nivel.LIVIANO.colorear);
    }

    @Test
    void unaLineaMuyLargaPasaAModoLiviano() {
        assertEquals(Nivel.LIVIANO, Rendimiento.evaluar("a".repeat(Rendimiento.LIVIANO_LINEA_LARGA + 1) + "\nb"));
    }

    @Test
    void unMinificadoGigantePasaAModoMinimo() {
        assertEquals(Nivel.MINIMO, Rendimiento.evaluar("a".repeat(Rendimiento.MINIMO_LINEA_LARGA + 1)));
        assertFalse(Nivel.MINIMO.colorear);
    }

    @Test
    void muchosCaracteresPasanAModoMinimo() {
        assertEquals(Nivel.MINIMO, Rendimiento.evaluar(Rendimiento.MINIMO_CARACTERES, 10, 10));
        assertEquals(Nivel.LIVIANO, Rendimiento.evaluar(Rendimiento.LIVIANO_CARACTERES, 10, 10));
        assertEquals("modo mínimo", Nivel.MINIMO.etiqueta);
        assertTrue(Nivel.MINIMO.recortado());
        assertFalse(Nivel.NORMAL.recortado());
    }
}
