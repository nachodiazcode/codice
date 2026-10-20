package codice.editor;

import java.nio.file.Path;
import java.util.Locale;

/** Qué comando de consola corre un archivo según su extensión, con la ruta bien citada para el shell. */
public final class Ejecutable {
    private Ejecutable() {
    }

    /** El comando para ejecutar el archivo, o null si Códice no sabe cómo correrlo. */
    public static String comando(Path ruta, boolean windows) {
        if (ruta == null || ruta.getFileName() == null) {
            return null;
        }
        String nombre = ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        String citado = citar(ruta, windows);
        if (nombre.endsWith(".js") || nombre.endsWith(".mjs") || nombre.endsWith(".cjs")) {
            return "node " + citado;
        }
        if (nombre.endsWith(".php") || nombre.endsWith(".phtml")) {
            return "php " + citado;
        }
        if (nombre.endsWith(".java")) {
            return "java " + citado;
        }
        if (nombre.endsWith(".py")) {
            return "python3 " + citado;
        }
        if (nombre.endsWith(".sh") || nombre.endsWith(".bash") || nombre.endsWith(".zsh")) {
            return "sh " + citado;
        }
        return null;
    }

    /** La ruta absoluta entre comillas, escapando las comillas que traiga el nombre. */
    public static String citar(Path ruta, boolean windows) {
        String texto = ruta.toAbsolutePath().toString();
        if (windows) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return "'" + texto.replace("'", "'\\''") + "'";
    }
}
