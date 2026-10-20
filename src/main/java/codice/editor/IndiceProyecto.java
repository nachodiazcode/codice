package codice.editor;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Recorre una carpeta de proyecto sin entrar en dependencias ni en subidas de WordPress. */
public final class IndiceProyecto {
    public static final int MAXIMO = 30000;

    private static final Set<String> DIRECTORIOS = Set.of(
            ".git", ".svn", ".hg", ".idea", ".gradle", ".next", ".nuxt", ".svelte-kit",
            ".angular", ".cache", ".vercel", ".netlify", ".turbo", ".parcel-cache", ".output",
            "node_modules", "vendor", "dist", "build", "target", "coverage", "out", "bin",
            "__pycache__", ".venv", "venv", "bower_components");

    private static final Set<String> BINARIOS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp", "ico", "icns", "pdf", "zip", "jar", "war",
            "class", "exe", "dll", "so", "dylib", "mp3", "mp4", "mov", "woff", "woff2",
            "ttf", "otf", "eot", "gz", "tgz", "7z", "rar", "psd", "ai", "sketch");

    private IndiceProyecto() {
    }

    public static boolean ignorarDirectorio(Path dir) {
        if (dir == null || dir.getFileName() == null) {
            return false;
        }
        String nombre = dir.getFileName().toString();
        if (DIRECTORIOS.contains(nombre)) {
            return true;
        }
        Path padre = dir.getParent();
        if (padre != null && "wp-content".equals(padre.getFileName().toString())) {
            return nombre.equals("uploads") || nombre.equals("cache") || nombre.equals("upgrade");
        }
        return false;
    }

    public static boolean esBinarioPorNombre(Path ruta) {
        String nombre = ruta.getFileName() == null ? "" : ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        int punto = nombre.lastIndexOf('.');
        if (punto < 0 || punto == nombre.length() - 1) {
            return false;
        }
        return BINARIOS.contains(nombre.substring(punto + 1));
    }

    public static boolean omitirEnPaleta(Path ruta) {
        String nombre = ruta.getFileName() == null ? "" : ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        return nombre.endsWith(".min.js") || nombre.endsWith(".min.css") || nombre.endsWith(".map")
                || nombre.endsWith(".lock") || nombre.equals("package-lock.json")
                || nombre.equals("yarn.lock") || nombre.equals("composer.lock");
    }

    public static List<Path> listar(Path raiz) {
        if (raiz == null || !Files.isDirectory(raiz)) {
            return List.of();
        }
        List<Path> salida = new ArrayList<>();
        try {
            Files.walkFileTree(raiz, EnumSet.noneOf(FileVisitOption.class), 24, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (Files.isSymbolicLink(dir) && !dir.equals(raiz)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    if (!dir.equals(raiz) && ignorarDirectorio(dir)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (salida.size() >= MAXIMO) {
                        return FileVisitResult.TERMINATE;
                    }
                    if (attrs.isRegularFile() && !Files.isSymbolicLink(file) && !esBinarioPorNombre(file)) {
                        salida.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            return Collections.unmodifiableList(salida);
        }
        return Collections.unmodifiableList(salida);
    }
}
