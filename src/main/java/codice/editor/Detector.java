package codice.editor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Mira la carpeta y propone un lenguaje o un framework. */
public final class Detector {
    private Detector() {
    }

    public static Oficio mirar(Path raiz) {
        if (raiz == null || !Files.isDirectory(raiz)) {
            return null;
        }
        if (Files.isRegularFile(raiz.resolve("angular.json"))) {
            return Oficio.ANGULAR;
        }
        String paquete = leer(raiz.resolve("package.json"));
        if (paquete.contains("\"@angular/core\"")) {
            return Oficio.ANGULAR;
        }
        if (paquete.contains("\"react\"")) {
            return Oficio.REACT;
        }
        if (paquete.contains("\"vue\"")) {
            return Oficio.VUE;
        }
        if (paquete.contains("\"svelte\"")) {
            return Oficio.SVELTE;
        }
        if (paquete.contains("\"tailwindcss\"") || existe(raiz, "tailwind.config.js", "tailwind.config.ts", "tailwind.config.cjs")) {
            return Oficio.TAILWIND;
        }
        if (Files.isRegularFile(raiz.resolve("wp-config.php")) || Files.isDirectory(raiz.resolve("wp-content"))) {
            return Oficio.WORDPRESS;
        }
        if (Files.isRegularFile(raiz.resolve("composer.json"))) {
            return Oficio.PHP;
        }
        if (existe(raiz, "pom.xml", "build.gradle", "build.gradle.kts")) {
            return Oficio.JAVA;
        }
        if (Files.isRegularFile(raiz.resolve("requirements.txt")) || hayPython(raiz)) {
            return Oficio.PYTHON;
        }
        if (paquete.contains("\"typescript\"")) {
            return Oficio.TYPESCRIPT;
        }
        if (hayExtension(raiz, ".js")) {
            return Oficio.JAVASCRIPT;
        }
        return null;
    }

    private static boolean existe(Path raiz, String... nombres) {
        for (String nombre : nombres) {
            if (Files.isRegularFile(raiz.resolve(nombre))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hayPython(Path raiz) {
        return hayExtension(raiz, ".py");
    }

    private static boolean hayExtension(Path raiz, String extension) {
        try (DirectoryStream<Path> hijos = Files.newDirectoryStream(raiz)) {
            int vistos = 0;
            for (Path hijo : hijos) {
                if (++vistos > 200) {
                    break;
                }
                if (Files.isRegularFile(hijo) && hijo.getFileName().toString().toLowerCase().endsWith(extension)) {
                    return true;
                }
            }
        } catch (IOException ignored) {
            return false;
        }
        return false;
    }

    private static String leer(Path archivo) {
        if (!Files.isRegularFile(archivo)) {
            return "";
        }
        try {
            byte[] bytes = Files.readAllBytes(archivo);
            int tope = Math.min(bytes.length, 200_000);
            return new String(bytes, 0, tope, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
