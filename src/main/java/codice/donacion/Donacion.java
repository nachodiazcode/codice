package codice.donacion;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Cómo apoyar a Códice: los datos para transferir en Chile y el enlace de PayPal. Todo es voluntario y de lectura:
 * Códice nunca pide ni guarda datos de quien aporta.
 */
public final class Donacion {
    /** Lo que se muestra al abrir «Apoyar a Códice»; cualquier campo puede ir vacío. */
    public record Datos(String nombre, String rut, String banco, String cuenta, String correo, String paypal) {
        public boolean hayTransferencia() {
            return !rut.isBlank();
        }

        public boolean hayPaypal() {
            return !paypal.isBlank();
        }

        public boolean hayAlgo() {
            return hayTransferencia() || hayPaypal();
        }

        public String rutFormateado() {
            return formatoRut(rut);
        }

        /** En la Cuenta RUT el número de cuenta es el RUT sin el dígito verificador. */
        public String numeroCuenta() {
            int guion = rut.indexOf('-');
            return guion < 0 ? rut : rut.substring(0, guion);
        }

        /** Todo en un bloque de texto para pegarlo donde haga falta. */
        public String comoTexto() {
            StringBuilder sb = new StringBuilder();
            if (!nombre.isBlank()) {
                sb.append("Nombre: ").append(nombre).append('\n');
            }
            sb.append("RUT: ").append(rutFormateado()).append('\n');
            if (!banco.isBlank()) {
                sb.append("Banco: ").append(banco).append('\n');
            }
            if (!cuenta.isBlank()) {
                sb.append("Tipo de cuenta: ").append(cuenta).append('\n');
            }
            sb.append("Número de cuenta: ").append(numeroCuenta());
            if (!correo.isBlank()) {
                sb.append("\nCorreo: ").append(correo);
            }
            return sb.toString();
        }
    }

    private static final Datos VACIO = new Datos("", "", "", "", "", "");

    private Donacion() {
    }

    /** Los datos que vienen con Códice, o los de ~/.codice/donacion.properties si ese archivo existe. */
    public static Datos cargar() {
        Properties p = new Properties();
        try (InputStream recurso = Donacion.class.getResourceAsStream("/codice/donacion.properties")) {
            if (recurso != null) {
                p.load(new java.io.InputStreamReader(recurso, StandardCharsets.UTF_8));
            }
        } catch (IOException | IllegalArgumentException e) {
            return VACIO;
        }
        Path propio = Path.of(System.getProperty("user.home"), ".codice", "donacion.properties");
        if (Files.isRegularFile(propio)) {
            try (Reader lector = Files.newBufferedReader(propio, StandardCharsets.UTF_8)) {
                Properties otro = new Properties();
                otro.load(lector);
                p = otro;
            } catch (IOException | IllegalArgumentException e) {
                // Archivo ilegible: se usan los datos que vienen con Códice.
            }
        }
        return desde(p);
    }

    public static Datos desde(Properties p) {
        String rut = normalizarRut(p.getProperty("rut", ""));
        String paypal = p.getProperty("paypal", "").strip();
        return new Datos(p.getProperty("nombre", "").strip(), rut == null ? "" : rut,
                p.getProperty("banco", "").strip(), p.getProperty("cuenta", "").strip(),
                p.getProperty("correo", "").strip(), paypalUri(paypal) == null ? "" : paypal);
    }

    /** «11.111.111-1» → «11111111-1»; null si no es un RUT con dígito verificador correcto. */
    public static String normalizarRut(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.replace(".", "").replace(" ", "").toUpperCase(Locale.ROOT);
        int guion = limpio.lastIndexOf('-');
        if (guion < 0 && limpio.length() >= 2) {
            guion = limpio.length() - 1;
            limpio = limpio.substring(0, guion) + "-" + limpio.substring(guion);
        }
        if (guion < 6 || guion != limpio.length() - 2 || !limpio.substring(0, guion).chars().allMatch(Character::isDigit)) {
            return null;
        }
        char dv = limpio.charAt(limpio.length() - 1);
        if (!(Character.isDigit(dv) || dv == 'K')) {
            return null;
        }
        return digitoVerificador(limpio.substring(0, guion)) == dv ? limpio : null;
    }

    public static boolean rutValido(String texto) {
        return normalizarRut(texto) != null;
    }

    /** Módulo 11: los dígitos de derecha a izquierda por 2, 3, 4, 5, 6, 7, 2, 3… */
    static char digitoVerificador(String cuerpo) {
        int suma = 0;
        int factor = 2;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            suma += (cuerpo.charAt(i) - '0') * factor;
            factor = factor == 7 ? 2 : factor + 1;
        }
        int resto = 11 - suma % 11;
        return resto == 11 ? '0' : resto == 10 ? 'K' : (char) ('0' + resto);
    }

    /** «11111111-1» → «11.111.111-1». */
    public static String formatoRut(String normalizado) {
        if (normalizado == null || !normalizado.contains("-")) {
            return normalizado == null ? "" : normalizado;
        }
        String cuerpo = normalizado.substring(0, normalizado.indexOf('-'));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cuerpo.length(); i++) {
            if (i > 0 && (cuerpo.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(cuerpo.charAt(i));
        }
        return sb + normalizado.substring(normalizado.indexOf('-'));
    }

    /** Solo se abren enlaces https de PayPal; cualquier otra cosa se descarta. */
    public static URI paypalUri(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(texto.strip());
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean paypal = host.equals("paypal.me") || host.equals("www.paypal.me") || host.equals("paypal.com")
                    || host.endsWith(".paypal.com");
            return "https".equalsIgnoreCase(uri.getScheme()) && paypal && uri.getUserInfo() == null ? uri : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
