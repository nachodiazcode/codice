package codice.complementos;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Baja un archivo https con un tope de tamaño. No sigue redirecciones que salgan de https. */
public final class Descarga {
    public static final long MAXIMO = 40L * 1000L * 1000L;

    private Descarga() {
    }

    public static void bajar(List<String> urls, Path destino) throws IOException {
        IOException ultimo = null;
        for (String url : urls) {
            try {
                bajarUna(url, destino, MAXIMO);
                return;
            } catch (IOException e) {
                ultimo = e;
                Files.deleteIfExists(destino);
            }
        }
        if (ultimo == null) {
            throw new IOException("No hay una dirección para descargar.");
        }
        throw ultimo;
    }

    static void bajarUna(String url, Path destino, long maximo) throws IOException {
        String actual = url;
        for (int salto = 0; salto < 5; salto++) {
            if (!actual.toLowerCase(Locale.ROOT).startsWith("https://")) {
                throw new IOException("Solo se descargan direcciones https.");
            }
            HttpURLConnection conexion = (HttpURLConnection) URI.create(actual).toURL().openConnection();
            conexion.setInstanceFollowRedirects(false);
            conexion.setRequestProperty("User-Agent", "Codice/1.0");
            conexion.setRequestProperty("Accept", "*/*");
            conexion.setConnectTimeout(15000);
            conexion.setReadTimeout(60000);
            int codigo = conexion.getResponseCode();
            if (codigo >= 300 && codigo < 400) {
                String destinoRedir = conexion.getHeaderField("Location");
                conexion.disconnect();
                if (destinoRedir == null || destinoRedir.isBlank()) {
                    throw new IOException("La redirección viene vacía.");
                }
                if (destinoRedir.startsWith("/")) {
                    URI base = URI.create(actual);
                    destinoRedir = base.getScheme() + "://" + base.getHost() + destinoRedir;
                }
                actual = destinoRedir;
                continue;
            }
            if (codigo == 404) {
                conexion.disconnect();
                throw new IOException("No se encontró " + url);
            }
            if (codigo != 200) {
                conexion.disconnect();
                throw new IOException("El servidor respondió " + codigo);
            }
            long anunciado = conexion.getContentLengthLong();
            if (anunciado > maximo) {
                conexion.disconnect();
                throw new IOException("El archivo pasa de " + (maximo / 1_000_000) + " MB.");
            }
            Files.createDirectories(destino.getParent());
            try (InputStream entrada = conexion.getInputStream();
                 OutputStream salida = Files.newOutputStream(destino)) {
                copiar(entrada, salida, maximo);
            } finally {
                conexion.disconnect();
            }
            return;
        }
        throw new IOException("Demasiadas redirecciones.");
    }

    static void copiar(InputStream entrada, OutputStream salida, long maximo) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int leido;
        while ((leido = entrada.read(buffer)) >= 0) {
            total += leido;
            if (total > maximo) {
                throw new IOException("La descarga pasa de " + (maximo / 1_000_000) + " MB.");
            }
            salida.write(buffer, 0, leido);
        }
    }
}
