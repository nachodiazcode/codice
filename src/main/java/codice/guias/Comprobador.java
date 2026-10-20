package codice.guias;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Corre el bloque «verificar» de un paso en la carpeta del proyecto y dice si salió bien (código 0).
 * Tiene tiempo límite y suma al PATH las rutas de Homebrew y Docker, que no llegan al abrir Códice
 * desde el Finder.
 */
public final class Comprobador {
    private Comprobador() {
    }

    public record Resultado(boolean ok, String salida) {
    }

    private static final int SEGUNDOS = 25;

    public static Resultado comprobar(String comando, Path carpeta) {
        if (comando == null || comando.isBlank()) {
            return new Resultado(true, "");
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        List<String> linea = windows ? List.of("cmd", "/c", comando) : List.of("/bin/sh", "-c", comando);
        ProcessBuilder pb = new ProcessBuilder(linea).redirectErrorStream(true);
        if (carpeta != null && Files.isDirectory(carpeta)) {
            pb.directory(carpeta.toFile());
        }
        if (!windows) {
            Map<String, String> env = pb.environment();
            String path = env.getOrDefault("PATH", "/usr/bin:/bin");
            for (String extra : new String[] {"/opt/homebrew/bin", "/usr/local/bin",
                    "/Applications/Docker.app/Contents/Resources/bin", System.getProperty("user.home") + "/.docker/bin"}) {
                if (!(":" + path + ":").contains(":" + extra + ":")) {
                    path = path + ":" + extra;
                }
            }
            env.put("PATH", path);
        }
        try {
            Process p = pb.start();
            p.getOutputStream().close();
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            Thread lector = new Thread(() -> copiar(p.getInputStream(), salida), "codice-comprobar");
            lector.setDaemon(true);
            lector.start();
            if (!p.waitFor(SEGUNDOS, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Resultado(false, "Tardó más de " + SEGUNDOS + " segundos y lo detuve.");
            }
            lector.join(2000);
            String texto = salida.toString(StandardCharsets.UTF_8).strip();
            if (texto.length() > 2000) {
                texto = texto.substring(0, 2000) + "…";
            }
            return new Resultado(p.exitValue() == 0, texto);
        } catch (IOException e) {
            return new Resultado(false, "No se pudo ejecutar: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Resultado(false, "Interrumpido.");
        }
    }

    private static void copiar(InputStream entrada, ByteArrayOutputStream salida) {
        byte[] buffer = new byte[4096];
        try (entrada) {
            int n;
            while ((n = entrada.read(buffer)) > 0) {
                synchronized (salida) {
                    if (salida.size() < 64_000) {
                        salida.write(buffer, 0, n);
                    }
                }
            }
        } catch (IOException e) {
            // El proceso se cerró: basta con lo leído.
        }
    }
}
