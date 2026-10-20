package codice.complementos;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Descomprime un zip sin salir de la carpeta de destino. */
public final class ZipSeguro {
    private ZipSeguro() {
    }

    public static void extraer(Path zip, Path destino, long maximoBytes, int maximoEntradas) throws IOException {
        Files.createDirectories(destino);
        Path raiz = destino.toAbsolutePath().normalize();
        int entradas = 0;
        long bytes = 0;
        try (InputStream archivo = Files.newInputStream(zip);
             ZipInputStream entrada = new ZipInputStream(archivo)) {
            ZipEntry item;
            while ((item = entrada.getNextEntry()) != null) {
                entradas++;
                if (entradas > maximoEntradas) {
                    throw new IOException("El zip trae demasiados archivos.");
                }
                if (item.isDirectory()) {
                    Files.createDirectories(resolver(raiz, item.getName()));
                    continue;
                }
                Path salida = resolver(raiz, item.getName());
                if (salida.getParent() != null) {
                    Files.createDirectories(salida.getParent());
                }
                try (OutputStream escrito = Files.newOutputStream(salida)) {
                    byte[] buffer = new byte[8192];
                    int leido;
                    while ((leido = entrada.read(buffer)) >= 0) {
                        bytes += leido;
                        if (bytes > maximoBytes) {
                            throw new IOException("El zip descomprimido pasa de " + (maximoBytes / 1_000_000) + " MB.");
                        }
                        escrito.write(buffer, 0, leido);
                    }
                }
            }
        }
        if (entradas == 0) {
            throw new IOException("El zip está vacío.");
        }
    }

    public static Path buscarManifiesto(Path raiz) throws IOException {
        try (Stream<Path> walk = Files.walk(raiz, 3)) {
            return walk.filter(p -> p.getFileName() != null && p.getFileName().toString().equals("codice.properties"))
                    .findFirst()
                    .orElse(null);
        }
    }

    public static Path carpetaUnica(Path raiz) throws IOException {
        try (Stream<Path> hijos = Files.list(raiz)) {
            Listado lista = new Listado();
            hijos.forEach(lista::sumar);
            if (lista.archivos == 0 && lista.carpetas == 1) {
                return lista.unica;
            }
        }
        return raiz;
    }

    static Path resolver(Path raiz, String nombre) throws IOException {
        String limpio = nombre.replace('\\', '/');
        while (limpio.startsWith("/")) {
            limpio = limpio.substring(1);
        }
        Path destino = raiz;
        for (String parte : limpio.split("/")) {
            if (parte.isEmpty() || parte.equals(".")) {
                continue;
            }
            if (parte.equals("..")) {
                throw new IOException("El zip trae una ruta no permitida: " + nombre);
            }
            destino = destino.resolve(parte);
        }
        Path normal = destino.toAbsolutePath().normalize();
        if (!normal.startsWith(raiz)) {
            throw new IOException("El zip trae una ruta no permitida: " + nombre);
        }
        return normal;
    }

    private static final class Listado {
        int archivos;
        int carpetas;
        Path unica;

        void sumar(Path ruta) {
            if (Files.isDirectory(ruta)) {
                carpetas++;
                unica = ruta;
            } else {
                archivos++;
            }
        }
    }
}
