package codice.comunidad;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

/**
 * El único contacto de Códice con internet que no pide la persona directamente: sumar +1 al contador de
 * instalaciones de la web, y solo si la persona dijo que sí. No envía nombre, correo, IP propia ni nada del
 * equipo: el número y, si quiere, el código de quien la invitó (para sus créditos).
 *
 * <p>Mientras {@code codice/comunidad.properties} no tenga la dirección de la web, no se envía nada.
 */
public final class Comunidad {
    private Comunidad() {
    }

    /** La dirección https de la web de Códice, o "" si todavía no está publicada. */
    public static String web() {
        Properties p = new Properties();
        try (InputStream entrada = Comunidad.class.getResourceAsStream("/codice/comunidad.properties")) {
            if (entrada != null) {
                p.load(new InputStreamReader(entrada, StandardCharsets.UTF_8));
            }
        } catch (IOException | IllegalArgumentException e) {
            return "";
        }
        String url = p.getProperty("web", "").strip();
        return url.startsWith("https://") ? (url.endsWith("/") ? url.substring(0, url.length() - 1) : url) : "";
    }

    /** Ocho letras o números, como los que reparte la web (se aceptan de 6 a 12). */
    public static String normalizarCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return "";
        }
        String c = codigo.strip().toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
        return c.matches("[A-Z0-9]{6,12}") ? c : null;
    }

    /** El cuerpo exacto que se envía: el evento y el código (vacío si no hay). */
    public static String cuerpo(String codigo) {
        String c = codigo == null ? "" : codigo;
        return "{\"evento\":\"instalaciones\",\"ref\":\"" + c + "\"}";
    }

    /** Suma la instalación. Devuelve true si la web respondió bien. Corre fuera de la ventana. */
    public static boolean contarInstalacion(String web, String codigo) {
        if (web == null || !web.startsWith("https://")) {
            return false;
        }
        String c = normalizarCodigo(codigo);
        try {
            HttpURLConnection con = (HttpURLConnection) URI.create(web + "/api/sumar").toURL().openConnection();
            con.setRequestMethod("POST");
            con.setConnectTimeout(6000);
            con.setReadTimeout(6000);
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", "application/json");
            byte[] datos = cuerpo(c == null ? "" : c).getBytes(StandardCharsets.UTF_8);
            try (OutputStream salida = con.getOutputStream()) {
                salida.write(datos);
            }
            int codigoHttp = con.getResponseCode();
            con.disconnect();
            return codigoHttp >= 200 && codigoHttp < 300;
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }
}
