package codice.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.TemaInterfaz;
import codice.tema.Paleta;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ServicioResumenTest {
    @Test
    void avisaDesdeElViernesEnLaTarde() {
        assertFalse(ServicioResumen.toca(LocalDateTime.of(2026, 10, 15, 20, 0))); // jueves
        assertFalse(ServicioResumen.toca(LocalDateTime.of(2026, 10, 16, 16, 59))); // viernes temprano
        assertTrue(ServicioResumen.toca(LocalDateTime.of(2026, 10, 16, 17, 0)));
        assertTrue(ServicioResumen.toca(LocalDateTime.of(2026, 10, 18, 9, 0))); // domingo
        assertFalse(ServicioResumen.toca(LocalDateTime.of(2026, 10, 19, 9, 0))); // lunes
    }

    @Test
    void losColoresConSignificadoSiguenAlTema() {
        Paleta antes = Paleta.actual();
        try {
            Paleta clara = Paleta.TODAS.stream().filter(Paleta::claro).findFirst().orElseThrow();
            Paleta oscura = Paleta.TODAS.stream().filter(p -> !p.claro()).findFirst().orElseThrow();
            TemaInterfaz.aplicar(oscura);
            int oscuroPeligro = TemaInterfaz.PELIGRO.getRGB();
            TemaInterfaz.aplicar(clara);
            assertFalse(oscuroPeligro == TemaInterfaz.PELIGRO.getRGB(), "en tema claro el rojo se oscurece");
            assertTrue(brillo(TemaInterfaz.EXITO) < 0.5, "el verde se lee sobre blanco");
        } finally {
            TemaInterfaz.aplicar(antes);
        }
        assertEquals(antes.id(), Paleta.actual().id());
    }

    private static double brillo(java.awt.Color c) {
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255;
    }
}
