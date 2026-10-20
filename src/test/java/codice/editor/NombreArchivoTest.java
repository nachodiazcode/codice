package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NombreArchivoTest {
    @Test
    void cambiaLaExtensionAlElegirOtroFormato() {
        assertEquals("sin-título.py", NombreArchivo.sugerido("sin título", Lenguaje.PYTHON));
        assertEquals("app.ts", NombreArchivo.sugerido("app.js", Lenguaje.TYPESCRIPT));
        assertEquals("app.test.css", NombreArchivo.sugerido("app.test.js", Lenguaje.CSS));
    }

    @Test
    void conservaElNombreSiYaEsDeEseFormato() {
        assertEquals("app.js", NombreArchivo.sugerido("app.js", Lenguaje.JAVASCRIPT));
        assertEquals("index.htm", NombreArchivo.sugerido("index.htm", Lenguaje.HTML));
        assertEquals("notas.md", NombreArchivo.sugerido("notas.md", Lenguaje.MARKDOWN));
    }

    @Test
    void completaSoloCuandoFalta() {
        assertEquals("pagina.html", NombreArchivo.completar("pagina", Lenguaje.HTML));
        assertEquals("pagina.php", NombreArchivo.completar("pagina.php", Lenguaje.HTML));
        assertEquals(".env", NombreArchivo.completar(".env", Lenguaje.TEXTO));
    }

    @Test
    void extensiones() {
        assertEquals("a.b", NombreArchivo.sinExtension("a.b.c"));
        assertEquals(".env", NombreArchivo.sinExtension(".env"));
        assertTrue(NombreArchivo.tieneExtension("a.c"));
        assertFalse(NombreArchivo.tieneExtension("a."));
        assertFalse(NombreArchivo.tieneExtension("Makefile"));
    }
}
