package codice.guias;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Todas las guías: las que trae Códice y las que la persona deja en ~/.codice/guias (que pueden reemplazarlas). */
public final class Biblioteca {
    private Biblioteca() {
    }

    public static Path carpetaPropia() {
        return Path.of(System.getProperty("user.home"), ".codice", "guias");
    }

    public static List<Guia> cargar() {
        return cargar(carpetaPropia());
    }

    public static List<Guia> cargar(Path propias) {
        Map<String, Guia> porId = new LinkedHashMap<>();
        for (Guia g : incluidas()) {
            porId.put(g.id(), g);
        }
        if (propias != null && Files.isDirectory(propias)) {
            try (Stream<Path> archivos = Files.list(propias)) {
                for (Path p : archivos.filter(x -> x.toString().endsWith(".md")).sorted().toList()) {
                    try {
                        Guia g = LectorGuia.leer(Files.readString(p, StandardCharsets.UTF_8));
                        if (!g.pasos().isEmpty()) {
                            porId.put(g.id(), g);
                        }
                    } catch (IOException | RuntimeException e) {
                        // Una guía mal escrita no impide ver las demás.
                    }
                }
            } catch (IOException e) {
                // Sin acceso a la carpeta: quedan las incluidas.
            }
        }
        return new ArrayList<>(porId.values());
    }

    static List<Guia> incluidas() {
        List<Guia> salida = new ArrayList<>();
        for (String nombre : leerRecurso("indice.txt").split("\n")) {
            if (!nombre.isBlank()) {
                salida.add(LectorGuia.leer(leerRecurso(nombre.strip())));
            }
        }
        return salida;
    }

    private static String leerRecurso(String nombre) {
        try (InputStream entrada = Biblioteca.class.getResourceAsStream("/codice/guias/" + nombre)) {
            if (entrada == null) {
                return "";
            }
            StringBuilder b = new StringBuilder();
            try (BufferedReader lector = new BufferedReader(new InputStreamReader(entrada, StandardCharsets.UTF_8))) {
                lector.lines().forEach(l -> b.append(l).append('\n'));
            }
            return b.toString();
        } catch (IOException e) {
            return "";
        }
    }
}
