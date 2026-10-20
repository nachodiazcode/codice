package codice.complementos;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Una dirección de GitHub, GitLab o un zip https. */
public final class Origen {
    public enum Tipo { GITHUB, GITLAB, ZIP }

    public final Tipo tipo;
    public final String usuario;
    public final String repo;
    public final String ruta;
    public final String urlZip;
    public final String id;

    private Origen(Tipo tipo, String usuario, String repo, String ruta, String urlZip, String id) {
        this.tipo = tipo;
        this.usuario = usuario;
        this.repo = repo;
        this.ruta = ruta;
        this.urlZip = urlZip;
        this.id = id;
    }

    public List<String> archivos() {
        if (tipo == Tipo.ZIP) {
            return List.of(urlZip);
        }
        if (tipo == Tipo.GITHUB) {
            return List.of(
                    "https://github.com/" + usuario + "/" + repo + "/archive/refs/heads/main.zip",
                    "https://github.com/" + usuario + "/" + repo + "/archive/refs/heads/master.zip");
        }
        return List.of(
                "https://gitlab.com/" + ruta + "/-/archive/main/" + repo + "-main.zip",
                "https://gitlab.com/" + ruta + "/-/archive/master/" + repo + "-master.zip");
    }

    public static Origen parsear(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Escribe un repositorio, por ejemplo usuario/proyecto.");
        }
        String t = texto.trim();
        if (t.endsWith(".git")) {
            t = t.substring(0, t.length() - 4);
        }
        while (t.endsWith("/")) {
            t = t.substring(0, t.length() - 1);
        }
        String bajo = t.toLowerCase(Locale.ROOT);
        if (bajo.startsWith("http://") || bajo.startsWith("file:") || bajo.startsWith("javascript:")
                || bajo.startsWith("ftp://")) {
            throw new IllegalArgumentException("Solo se descargan direcciones https.");
        }
        if (bajo.startsWith("https://")) {
            return desdeUrl(t);
        }
        String[] partes = t.split("/");
        if (partes.length == 2 && segmentoValido(partes[0]) && segmentoValido(partes[1])) {
            return github(partes[0], partes[1]);
        }
        throw new IllegalArgumentException("No reconozco esa dirección. Prueba usuario/proyecto o una URL https.");
    }

    private static Origen desdeUrl(String texto) {
        URI uri;
        try {
            uri = URI.create(texto);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La dirección no es válida.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        String camino = uri.getPath() == null ? "" : uri.getPath();
        if (camino.endsWith(".git")) {
            camino = camino.substring(0, camino.length() - 4);
        }
        List<String> segmentos = segmentos(camino);
        if (host.equals("github.com")) {
            if (segmentos.size() < 2) {
                throw new IllegalArgumentException("Falta el usuario o el repositorio de GitHub.");
            }
            return github(segmentos.get(0), segmentos.get(1));
        }
        if (host.equals("gitlab.com")) {
            int corte = segmentos.indexOf("-");
            List<String> proyecto = corte < 0 ? segmentos : segmentos.subList(0, corte);
            if (proyecto.size() < 2) {
                throw new IllegalArgumentException("Falta el grupo o el proyecto de GitLab.");
            }
            for (String parte : proyecto) {
                if (!segmentoValido(parte)) {
                    throw new IllegalArgumentException("El proyecto de GitLab no es válido.");
                }
            }
            String repo = proyecto.get(proyecto.size() - 1);
            String ruta = String.join("/", proyecto);
            return new Origen(Tipo.GITLAB, proyecto.get(0), repo, ruta, null, idDe(ruta.replace('/', '-')));
        }
        if (camino.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            if (segmentos.isEmpty()) {
                throw new IllegalArgumentException("El zip no tiene nombre.");
            }
            String nombre = segmentos.get(segmentos.size() - 1);
            if (nombre.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                nombre = nombre.substring(0, nombre.length() - 4);
            }
            return new Origen(Tipo.ZIP, null, nombre, null, texto, idDe(nombre));
        }
        throw new IllegalArgumentException("Usa GitHub, GitLab o un zip que empiece por https.");
    }

    private static Origen github(String usuario, String repo) {
        if (!segmentoValido(usuario) || !segmentoValido(repo)) {
            throw new IllegalArgumentException("El repositorio de GitHub no es válido.");
        }
        return new Origen(Tipo.GITHUB, usuario, repo, usuario + "/" + repo, null, idDe(usuario + "-" + repo));
    }

    private static List<String> segmentos(String camino) {
        List<String> salida = new ArrayList<>();
        for (String parte : camino.split("/")) {
            if (!parte.isBlank()) {
                salida.add(parte);
            }
        }
        return salida;
    }

    static boolean segmentoValido(String texto) {
        if (texto == null || texto.isBlank() || texto.equals(".") || texto.equals("..")) {
            return false;
        }
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    static String idDe(String texto) {
        StringBuilder salida = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-') {
                salida.append(c);
            } else {
                salida.append('-');
            }
        }
        String id = salida.toString().replaceAll("-{2,}", "-");
        if (id.length() > 80) {
            id = id.substring(0, 80);
        }
        if (id.isBlank()) {
            return "complemento";
        }
        return id;
    }
}
