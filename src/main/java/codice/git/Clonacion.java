package codice.git;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Entiende lo que la persona pega para clonar: una URL https (GitHub, GitLab, Bitbucket…), una dirección
 * SSH (git@github.com:usuario/repo.git) o el atajo «usuario/repo» de GitHub. Rechaza lo que podría
 * engañar a git: opciones disfrazadas («-u…»), transportes ext:: o file:// y espacios.
 */
public final class Clonacion {
    private Clonacion() {
    }

    private static final Pattern ATAJO = Pattern.compile("([A-Za-z0-9][A-Za-z0-9-]{0,38})/([A-Za-z0-9._-]{1,100})");
    private static final Pattern HTTPS = Pattern.compile("https://([A-Za-z0-9.-]+\\.[A-Za-z]{2,})(?::\\d{1,5})?/"
            + "([A-Za-z0-9._~/-]+?)/?");
    private static final Pattern SSH = Pattern.compile("(?:ssh://)?git@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})[:/]"
            + "([A-Za-z0-9._~/-]+)");

    /** La dirección lista para git, o null si no se reconoce o no es segura. */
    public static String normalizar(String entrada) {
        if (entrada == null) {
            return null;
        }
        String t = entrada.strip();
        if (t.isEmpty() || t.startsWith("-") || t.contains(" ") || t.contains("..")
                || t.toLowerCase(Locale.ROOT).startsWith("ext::") || t.contains("::")) {
            return null;
        }
        if (t.startsWith("git clone ")) {
            return null;
        }
        Matcher atajo = ATAJO.matcher(t);
        if (atajo.matches()) {
            return "https://github.com/" + atajo.group(1) + "/" + sinGit(atajo.group(2)) + ".git";
        }
        Matcher https = HTTPS.matcher(t);
        if (https.matches()) {
            String ruta = https.group(2);
            // De una página de GitHub (…/tree/main/src) se queda con usuario/repo.
            if (https.group(1).equalsIgnoreCase("github.com")) {
                String[] partes = ruta.split("/");
                if (partes.length < 2) {
                    return null;
                }
                return "https://github.com/" + partes[0] + "/" + sinGit(partes[1]) + ".git";
            }
            return t.endsWith("/") ? t.substring(0, t.length() - 1) : t;
        }
        Matcher ssh = SSH.matcher(t);
        if (ssh.matches()) {
            return t;
        }
        return null;
    }

    /** El nombre de la carpeta que quedará: el del repositorio, sin «.git». */
    public static String carpeta(String url) {
        String t = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        String ultimo = t.substring(Math.max(t.lastIndexOf('/'), t.lastIndexOf(':')) + 1);
        String nombre = sinGit(ultimo).replaceAll("[^A-Za-z0-9._-]", "-");
        return nombre.isBlank() || nombre.startsWith(".") ? "repositorio" : nombre;
    }

    /** ¿Es de GitHub? Entonces conviene clonar con gh, que ya trae la sesión para repos privados. */
    public static boolean deGithub(String url) {
        return url.startsWith("https://github.com/") || url.startsWith("git@github.com:");
    }

    private static String sinGit(String nombre) {
        return nombre.endsWith(".git") ? nombre.substring(0, nombre.length() - 4) : nombre;
    }
}
