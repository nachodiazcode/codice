package codice.comunidad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ComunidadTest {
    @Test
    void sinWebPublicadaNoSeEnviaNada() {
        String web = Comunidad.web();
        assertTrue(web.isEmpty() || web.startsWith("https://"), "solo https: " + web);
        assertFalse(Comunidad.contarInstalacion("", "ABCD2345"));
        assertFalse(Comunidad.contarInstalacion("http://inseguro.cl", "ABCD2345"), "solo https");
    }

    @Test
    void normalizaYValidaCodigos() {
        assertEquals("ABCD2345", Comunidad.normalizarCodigo(" abcd-2345 "));
        assertEquals("", Comunidad.normalizarCodigo(""));
        assertNull(Comunidad.normalizarCodigo("ABC"));
        assertNull(Comunidad.normalizarCodigo("ABCD\"},{\"x"));
    }

    @Test
    void elCuerpoNoLlevaDatosPersonales() {
        assertEquals("{\"evento\":\"instalaciones\",\"ref\":\"ABCD2345\"}", Comunidad.cuerpo("ABCD2345"));
        assertEquals("{\"evento\":\"instalaciones\",\"ref\":\"\"}", Comunidad.cuerpo(null));
    }
}
