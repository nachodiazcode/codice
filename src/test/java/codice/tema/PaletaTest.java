package codice.tema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Detector;
import codice.editor.Lenguaje;
import codice.editor.Oficio;
import codice.editor.Vocabulario;
import codice.ia.Completar;
import codice.sala.Motor;
import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rsyntaxtextarea.Token;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PaletaTest {
    @Test
    void cadaPaletaSePuedeCargar() throws Exception {
        Font fuente = new Font(Font.MONOSPACED, Font.PLAIN, 14);
        for (Paleta paleta : Paleta.TODAS) {
            Theme tema = Theme.load(new ByteArrayInputStream(paleta.xml().getBytes(StandardCharsets.UTF_8)), fuente);
            assertNotNull(tema.scheme.getStyle(Token.RESERVED_WORD).foreground);
            assertEquals(paleta.editor(), tema.bgColor);
        }
        assertEquals(Paleta.GRUVBOX, Paleta.porId("no-existe"));
    }

    @Test
    void detectaReactYSugierePalabras(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("package.json"), "{\"dependencies\":{\"react\":\"18.0.0\"}}");
        assertEquals(Oficio.REACT, Detector.mirar(dir));
        assertFalseVacio(Vocabulario.buscar(Lenguaje.JAVASCRIPT, Oficio.REACT, "fun", "const listo = 1;"));
        assertEquals("function", Vocabulario.buscar(Lenguaje.JAVASCRIPT, null, "fun", "").get(0).titulo());
    }

    @Test
    void laRespuestaDeLaIaSeLeeSinRed() {
        String json = "{\"output\":[{\"content\":[{\"type\":\"output_text\",\"text\":\"const saludo = 1\"}]}]}";
        assertEquals("const saludo = 1", Completar.extraer(json));
        assertEquals("const n = 1", Completar.limpiar("```js\nconst n = 1\n```"));
    }

    @Test
    void laPiezaSuenaSinPasarse() {
        float pico = 0;
        for (long n = 0; n < 8000; n += 20) {
            float[] par = Motor.tono(Motor.Pieza.BRASA, n);
            pico = Math.max(pico, Math.abs(par[0]));
            assertTrue(par[0] <= 1f && par[0] >= -1f);
        }
        assertTrue(pico > 0.05f);
    }

    private static void assertFalseVacio(java.util.List<?> lista) {
        assertTrue(!lista.isEmpty());
    }
}
