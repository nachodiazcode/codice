package codice.donacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.jupiter.api.Test;

class DonacionTest {
    @Test
    void validaElDigitoVerificadorEnTodosSusFormatos() {
        assertEquals("11111111-1", Donacion.normalizarRut("11111111-1"));
        assertEquals("11111111-1", Donacion.normalizarRut("11.111.111-1"));
        assertEquals("11111111-1", Donacion.normalizarRut(" 11.111.111 - 1".replace(" - ", "-")));
        assertEquals("11111111-1", Donacion.normalizarRut("111111111"));
        assertEquals("10000013-K", Donacion.normalizarRut("10.000.013-k"));
        assertEquals("12345678-5", Donacion.normalizarRut("12345678-5"));
        assertTrue(Donacion.rutValido("11111111-1"));
        assertFalse(Donacion.rutValido("11111111-2"), "dígito equivocado");
        assertFalse(Donacion.rutValido("11111111-K"));
        assertFalse(Donacion.rutValido("abc"));
        assertFalse(Donacion.rutValido("12-3"));
        assertFalse(Donacion.rutValido(""));
        assertFalse(Donacion.rutValido(null));
    }

    @Test
    void daFormatoYNumeroDeCuenta() {
        assertEquals("11.111.111-1", Donacion.formatoRut("11111111-1"));
        assertEquals("1.234.567-4", Donacion.formatoRut("1234567-4"));
        assertEquals("", Donacion.formatoRut(null));
        Donacion.Datos d = Donacion.desde(propiedades("rut=11111111-1\nbanco=BancoEstado\ncuenta=Cuenta RUT"));
        assertEquals("11.111.111-1", d.rutFormateado());
        assertEquals("11111111", d.numeroCuenta(), "en la Cuenta RUT es el RUT sin dígito verificador");
        String texto = d.comoTexto();
        assertTrue(texto.contains("RUT: 11.111.111-1"));
        assertTrue(texto.contains("Banco: BancoEstado"));
        assertTrue(texto.contains("Tipo de cuenta: Cuenta RUT"));
        assertTrue(texto.contains("Número de cuenta: 11111111"));
        assertFalse(texto.contains("Nombre:"), "sin nombre no se inventa uno");
        assertFalse(texto.contains("Correo:"));
    }

    @Test
    void elRepositorioNoTraeDatosPersonales() throws Exception {
        Properties p = new Properties();
        try (InputStream in = Donacion.class.getResourceAsStream("/codice/donacion.properties")) {
            assertNotNull(in);
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        for (String clave : p.stringPropertyNames()) {
            assertEquals("", p.getProperty(clave).strip(), clave + " tiene que ir en ~/.codice, no en el código");
        }
        assertFalse(Donacion.desde(p).hayAlgo(), "sin el archivo propio no se muestra el botón de apoyar");
    }

    @Test
    void unRutMalEscritoSeDescartaEnVezDeMostrarseMal() {
        Donacion.Datos d = Donacion.desde(propiedades("rut=11111111-9"));
        assertFalse(d.hayTransferencia());
        assertFalse(d.hayAlgo());
    }

    @Test
    void soloSeAbrenEnlacesHttpsDePaypal() {
        assertNotNull(Donacion.paypalUri("https://paypal.me/codice"));
        assertNotNull(Donacion.paypalUri("https://www.paypal.me/codice/5"));
        assertNotNull(Donacion.paypalUri("https://www.paypal.com/donate/?hosted_button_id=ABC123"));
        for (String mala : new String[] {"http://paypal.me/codice", "javascript:alert(1)", "https://evil.com/paypal.com",
                "https://paypal.com.evil.com/x", "https://paypal.com@evil.com/", "file:///etc/passwd", "paypal.me/codice",
                "", "   ", "https://", "https://exa mple.com"}) {
            assertNull(Donacion.paypalUri(mala), mala);
        }
        assertTrue(Donacion.desde(propiedades("paypal=https://paypal.me/codice")).hayPaypal());
        assertFalse(Donacion.desde(propiedades("paypal=https://evil.com")).hayPaypal());
    }

    private static Properties propiedades(String texto) {
        Properties p = new Properties();
        try {
            p.load(new java.io.StringReader(texto));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        return p;
    }
}
