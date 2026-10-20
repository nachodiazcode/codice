package codice.editor;

import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Ordena rutas por una consulta escrita a medias, como la paleta de archivos. */
public final class BusquedaDifusa {
    private BusquedaDifusa() {
    }

    public record Coincidencia(Path ruta, String etiqueta, int puntaje) {
    }

    public static int puntaje(String texto, String consulta) {
        if (consulta == null || consulta.isEmpty()) {
            return 1;
        }
        if (texto == null) {
            return 0;
        }
        String t = plano(texto);
        String c = plano(consulta);
        int ti = 0;
        int score = 0;
        int racha = 0;
        int anterior = -2;
        for (int i = 0; i < c.length(); i++) {
            char ch = c.charAt(i);
            int hallado = t.indexOf(ch, ti);
            if (hallado < 0) {
                return 0;
            }
            racha = hallado == anterior + 1 ? racha + 1 : 1;
            score += 8 + racha * 6;
            if (hallado == 0 || esSeparador(t.charAt(hallado - 1))) {
                score += 12;
            }
            anterior = hallado;
            ti = hallado + 1;
        }
        score -= Math.max(0, t.length() - c.length()) / 4;
        return Math.max(score, 1);
    }

    public static List<Coincidencia> mejores(List<Path> archivos, Path raiz, String consulta, int limite) {
        List<Coincidencia> salida = new ArrayList<>();
        String q = consulta == null ? "" : consulta.trim();
        if (q.isEmpty()) {
            List<Path> ordenados = new ArrayList<>(archivos);
            ordenados.sort(Comparator
                    .comparingInt((Path p) -> p.getNameCount())
                    .thenComparing(p -> etiqueta(raiz, p)));
            for (Path ruta : ordenados) {
                if (IndiceProyecto.omitirEnPaleta(ruta)) {
                    continue;
                }
                salida.add(new Coincidencia(ruta, etiqueta(raiz, ruta), 1));
                if (salida.size() >= limite) {
                    break;
                }
            }
            return salida;
        }
        for (Path ruta : archivos) {
            if (IndiceProyecto.omitirEnPaleta(ruta)) {
                continue;
            }
            String relativa = etiqueta(raiz, ruta);
            String nombre = ruta.getFileName().toString();
            int porNombre = puntaje(nombre, q);
            int porRuta = puntaje(relativa, q);
            int total = Math.max(porNombre + (porNombre > 0 ? 30 : 0), porRuta);
            if (total > 0) {
                salida.add(new Coincidencia(ruta, relativa, total));
            }
        }
        salida.sort(Comparator
                .comparingInt(Coincidencia::puntaje).reversed()
                .thenComparing(Coincidencia::etiqueta));
        if (salida.size() > limite) {
            return new ArrayList<>(salida.subList(0, limite));
        }
        return salida;
    }

    public static String etiqueta(Path raiz, Path ruta) {
        if (raiz != null && ruta.startsWith(raiz)) {
            return raiz.relativize(ruta).toString().replace('\\', '/');
        }
        return ruta.toString().replace('\\', '/');
    }

    static String plano(String texto) {
        String n = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT);
    }

    private static boolean esSeparador(char c) {
        return c == '/' || c == '\\' || c == '.' || c == '_' || c == '-' || c == ' ';
    }
}
