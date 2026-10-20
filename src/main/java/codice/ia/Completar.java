package codice.ia;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Pide a la API de xAI el trozo que sigue al cursor. No guarda la clave en el código. */
public final class Completar {
    private Completar() {
    }

    public static String pedir(String clave, String lenguaje, String antes) throws IOException {
        if (clave == null || clave.isBlank()) {
            throw new IOException("Falta la clave de la IA.");
        }
        String contexto = antes == null ? "" : antes;
        if (contexto.length() > 1800) {
            contexto = contexto.substring(contexto.length() - 1800);
        }
        String pedido = "Completa el código. Responde solo con el fragmento que falta, "
                + "sin markdown y en una sola línea. Lenguaje: " + (lenguaje == null ? "texto" : lenguaje)
                + ".\n" + contexto;
        String cuerpo = "{\"model\":\"grok-4.7\",\"input\":" + json(pedido) + "}";
        HttpURLConnection conexion = (HttpURLConnection) URI.create("https://api.x.ai/v1/responses").toURL().openConnection();
        conexion.setRequestMethod("POST");
        conexion.setInstanceFollowRedirects(false);
        conexion.setConnectTimeout(8000);
        conexion.setReadTimeout(12000);
        conexion.setDoOutput(true);
        conexion.setRequestProperty("Authorization", "Bearer " + clave.trim());
        conexion.setRequestProperty("Content-Type", "application/json");
        conexion.setRequestProperty("User-Agent", "Codice/1.0");
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        conexion.setFixedLengthStreamingMode(bytes.length);
        conexion.getOutputStream().write(bytes);
        int codigo = conexion.getResponseCode();
        InputStream entrada = codigo >= 400 ? conexion.getErrorStream() : conexion.getInputStream();
        String respuesta = entrada == null ? "" : new String(entrada.readNBytes(20_000), StandardCharsets.UTF_8);
        conexion.disconnect();
        if (codigo == 401 || codigo == 403) {
            throw new IOException("La clave de la IA no sirve.");
        }
        if (codigo != 200) {
            throw new IOException("La IA respondió " + codigo + ".");
        }
        return limpiar(extraer(respuesta));
    }

    public static String claveDisponible() {
        String entorno = System.getenv("XAI_API_KEY");
        return entorno == null ? "" : entorno.trim();
    }

    public static String extraer(String json) {
        if (json == null) {
            return "";
        }
        int tipo = json.indexOf("\"output_text\"");
        if (tipo < 0) {
            return "";
        }
        int marca = json.indexOf("\"text\"", tipo);
        if (marca < 0) {
            return "";
        }
        int dosPuntos = json.indexOf(':', marca + 6);
        if (dosPuntos < 0) {
            return "";
        }
        int comilla = json.indexOf('"', dosPuntos + 1);
        if (comilla < 0) {
            return "";
        }
        StringBuilder salida = new StringBuilder();
        for (int i = comilla + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char n = json.charAt(++i);
                switch (n) {
                    case 'n' -> salida.append('\n');
                    case 'r' -> salida.append('\r');
                    case 't' -> salida.append('\t');
                    case '"' -> salida.append('"');
                    case '\\' -> salida.append('\\');
                    case 'u' -> {
                        if (i + 4 < json.length()) {
                            String hex = json.substring(i + 1, i + 5);
                            try {
                                salida.append((char) Integer.parseInt(hex, 16));
                                i += 4;
                            } catch (NumberFormatException e) {
                                salida.append(n);
                            }
                        }
                    }
                    default -> salida.append(n);
                }
                continue;
            }
            if (c == '"') {
                break;
            }
            salida.append(c);
        }
        return salida.toString();
    }

    public static String limpiar(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto.trim();
        if (t.startsWith("```")) {
            int salto = t.indexOf('\n');
            if (salto >= 0) {
                t = t.substring(salto + 1);
            }
            if (t.endsWith("```")) {
                t = t.substring(0, t.length() - 3);
            }
            t = t.trim();
        }
        int linea = t.indexOf('\n');
        if (linea >= 0) {
            t = t.substring(0, linea).trim();
        }
        if (t.length() > 160) {
            t = t.substring(0, 160);
        }
        return t;
    }

    private static String json(String texto) {
        StringBuilder salida = new StringBuilder("\"");
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"' -> salida.append("\\\"");
                case '\\' -> salida.append("\\\\");
                case '\n' -> salida.append("\\n");
                case '\r' -> salida.append("\\r");
                case '\t' -> salida.append("\\t");
                default -> {
                    if (c < 0x20) {
                        salida.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        salida.append(c);
                    }
                }
            }
        }
        return salida.append('"').toString();
    }
}
