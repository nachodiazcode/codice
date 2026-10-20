package codice.comun;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;

/**
 * Escribe archivos sin dejarlos a medias: primero a un temporal en la misma carpeta, lo baja a disco y
 * recién entonces lo pone en su lugar. Si algo falla, el original queda intacto y el temporal se borra.
 * Respeta enlaces simbólicos (escribe en el archivo real) y conserva los permisos del original.
 */
public final class ArchivoSeguro {
    private ArchivoSeguro() {
    }

    public static void escribir(Path archivo, String texto) throws IOException {
        escribir(archivo, texto.getBytes(StandardCharsets.UTF_8));
    }

    public static void escribir(Path archivo, byte[] bytes) throws IOException {
        Path destino = Files.exists(archivo) ? archivo.toRealPath() : archivo.toAbsolutePath();
        Path carpeta = destino.getParent();
        Files.createDirectories(carpeta);
        Path temporal;
        try {
            temporal = Files.createTempFile(carpeta, "." + nombre(destino), ".tmp");
        } catch (AccessDeniedException e) {
            // Carpeta sin permiso de escritura pero archivo sí: no queda otra que escribir encima.
            Files.write(destino, bytes);
            return;
        }
        try {
            try (FileChannel canal = FileChannel.open(temporal, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    canal.write(buffer);
                }
                canal.force(true);
            }
            copiarPermisos(destino, temporal);
            try {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private static void copiarPermisos(Path original, Path copia) {
        if (!Files.exists(original)) {
            return;
        }
        try {
            PosixFileAttributeView vista = Files.getFileAttributeView(original, PosixFileAttributeView.class);
            if (vista != null) {
                Files.setPosixFilePermissions(copia, vista.readAttributes().permissions());
            }
        } catch (IOException | UnsupportedOperationException e) {
            // Sin permisos POSIX (Windows) o sin acceso a ellos: el temporal queda con los de siempre.
        }
    }

    private static String nombre(Path archivo) {
        String n = archivo.getFileName().toString();
        return n.length() > 40 ? n.substring(0, 40) : n;
    }
}
