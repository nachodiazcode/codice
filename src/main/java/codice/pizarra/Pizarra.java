package codice.pizarra;

import codice.comun.ArchivoSeguro;
import codice.ia.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pizarra Scrum de un proyecto. Lee y escribe una carpeta:
 * historias/HU-XXXX.json (una por historia) y sprint.json.
 * No sabe de git: la sincronía la hace {@link Sincronia}.
 */
public final class Pizarra {
    public record Columna(String id, String nombre) {
    }

    public static final List<Columna> COLUMNAS = List.of(
            new Columna("por-hacer", "Por hacer"),
            new Columna("haciendo", "Haciendo"),
            new Columna("revision", "Revisión"),
            new Columna("hecho", "Hecho"));

    private static final String LETRAS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom AZAR = new SecureRandom();

    private final Path carpeta;

    public Pizarra(Path carpeta) {
        this.carpeta = carpeta;
    }

    public Path carpeta() {
        return carpeta;
    }

    public static Columna columna(String id) {
        for (Columna c : COLUMNAS) {
            if (c.id().equals(id)) {
                return c;
            }
        }
        return null;
    }

    /** Un id corto y al azar: dos personas creando historias a la vez no repiten. */
    public static String nuevoId() {
        StringBuilder b = new StringBuilder("HU-");
        for (int i = 0; i < 4; i++) {
            b.append(LETRAS.charAt(AZAR.nextInt(LETRAS.length())));
        }
        return b.toString();
    }

    /** Todas las historias, ordenadas por columna y posición. */
    public List<Historia> historias() {
        List<Historia> salida = new ArrayList<>();
        Path dir = carpeta.resolve("historias");
        if (!Files.isDirectory(dir)) {
            return salida;
        }
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(dir, "HU-*.json")) {
            for (Path archivo : archivos) {
                try {
                    Object v = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
                    if (v instanceof Map<?, ?> m) {
                        Historia h = Historia.deMapa(m);
                        if (!h.id().isBlank()) {
                            salida.add(h);
                        }
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Un archivo roto no tumba la pizarra.
                }
            }
        } catch (IOException ignored) {
            // Sin carpeta legible, pizarra vacía.
        }
        salida.sort(Comparator.comparingInt((Historia h) -> indice(h.columna()))
                .thenComparingDouble(Historia::orden).thenComparing(Historia::id));
        return salida;
    }

    public Map<String, Historia> porId() {
        Map<String, Historia> m = new LinkedHashMap<>();
        for (Historia h : historias()) {
            m.put(h.id(), h);
        }
        return m;
    }

    public void guardar(Historia h) throws IOException {
        Path dir = Files.createDirectories(carpeta.resolve("historias"));
        Path destino = dir.resolve(h.id() + ".json");
        ArchivoSeguro.escribir(destino, bonito(h.aMapa()));
    }

    public void borrar(String id) throws IOException {
        Files.deleteIfExists(carpeta.resolve("historias").resolve(id + ".json"));
    }

    public String sprint() {
        return leerSprint().getOrDefault("nombre", "Sprint 1");
    }

    public LocalDate finSprint() {
        try {
            String f = leerSprint().getOrDefault("fin", "");
            return f.isBlank() ? null : LocalDate.parse(f);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void sprint(String nombre, LocalDate fin) throws IOException {
        Files.createDirectories(carpeta);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nombre", nombre == null || nombre.isBlank() ? "Sprint 1" : nombre.strip());
        m.put("fin", fin == null ? "" : fin.toString());
        ArchivoSeguro.escribir(carpeta.resolve("sprint.json"), bonito(m));
    }

    private Map<String, String> leerSprint() {
        Map<String, String> salida = new LinkedHashMap<>();
        try {
            Object v = Json.leer(Files.readString(carpeta.resolve("sprint.json"), StandardCharsets.UTF_8));
            if (v instanceof Map<?, ?> m) {
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    salida.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Sin sprint guardado todavía.
        }
        return salida;
    }

    /** Un mensaje del equipo. Uno por archivo: dos personas escribiendo a la vez nunca chocan. */
    public record Mensaje(String id, String autor, String texto, java.time.Instant cuando) {
    }

    /** Los mensajes, del más antiguo al más nuevo. */
    public List<Mensaje> mensajes() {
        List<Mensaje> salida = new ArrayList<>();
        Path dir = carpeta.resolve("mensajes");
        if (!Files.isDirectory(dir)) {
            return salida;
        }
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(dir, "*.json")) {
            for (Path archivo : archivos) {
                try {
                    Object v = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
                    if (v instanceof Map<?, ?> m && m.get("texto") instanceof String texto) {
                        java.time.Instant cuando = java.time.Instant.EPOCH;
                        try {
                            cuando = java.time.Instant.parse(String.valueOf(m.get("cuando")));
                        } catch (RuntimeException ignored) {
                            // Sin hora válida va al principio.
                        }
                        salida.add(new Mensaje(String.valueOf(m.get("id")), String.valueOf(m.get("autor")), texto,
                                cuando));
                    }
                } catch (IOException | RuntimeException ignored) {
                    // Un mensaje roto no tumba el chat.
                }
            }
        } catch (IOException ignored) {
            // Sin carpeta legible, sin mensajes.
        }
        salida.sort(Comparator.comparing(Mensaje::cuando).thenComparing(Mensaje::id));
        return salida;
    }

    public Mensaje escribir(String autor, String texto) throws IOException {
        java.time.Instant ahora = java.time.Instant.now();
        String id = ahora.toEpochMilli() + "-" + nuevoId().substring(3);
        Mensaje m = new Mensaje(id, autor, texto.strip(), ahora);
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("id", m.id());
        datos.put("autor", m.autor());
        datos.put("texto", m.texto());
        datos.put("cuando", m.cuando().toString());
        Path dir = Files.createDirectories(carpeta.resolve("mensajes"));
        ArchivoSeguro.escribir(dir.resolve(id + ".json"), bonito(datos));
        return m;
    }

    /** Qué cambió entre dos fotos de la pizarra, contado en simple. Ignora lo que hizo «yo». */
    public static List<String> diferencias(Map<String, Historia> antes, Map<String, Historia> despues, String yo) {
        List<String> salida = new ArrayList<>();
        for (Historia h : despues.values()) {
            Historia v = antes.get(h.id());
            String quien = h.autor().isBlank() ? "Alguien" : h.autor();
            if (!h.autor().isBlank() && h.autor().equalsIgnoreCase(yo)) {
                continue;
            }
            if (v == null) {
                salida.add(quien + " creó " + h.id() + " «" + h.titulo() + "»");
            } else if (!v.columna().equals(h.columna())) {
                salida.add(quien + " movió " + h.id() + " «" + h.titulo() + "» a " + columna(h.columna()).nombre());
            } else if (!h.actualizada().equals(v.actualizada())) {
                salida.add(quien + " editó " + h.id() + " «" + h.titulo() + "»");
            }
        }
        for (Historia v : antes.values()) {
            if (!despues.containsKey(v.id())) {
                salida.add("Se borró " + v.id() + " «" + v.titulo() + "»");
            }
        }
        return salida;
    }

    /** Historias sin terminar que vencen hoy, mañana o ya vencieron. */
    public static List<String> vencimientos(List<Historia> historias, LocalDate hoy) {
        List<String> salida = new ArrayList<>();
        for (Historia h : historias) {
            if (h.vence() == null || h.hecha()) {
                continue;
            }
            long dias = ChronoUnit.DAYS.between(hoy, h.vence());
            String quien = h.responsable().isBlank() ? "" : " (" + h.responsable() + ")";
            if (dias < 0) {
                salida.add(h.id() + " «" + h.titulo() + "» venció hace " + (-dias) + (dias == -1 ? " día" : " días")
                        + quien);
            } else if (dias == 0) {
                salida.add(h.id() + " «" + h.titulo() + "» vence hoy" + quien);
            } else if (dias == 1) {
                salida.add(h.id() + " «" + h.titulo() + "» vence mañana" + quien);
            }
        }
        return salida;
    }

    private static int indice(String columna) {
        for (int i = 0; i < COLUMNAS.size(); i++) {
            if (COLUMNAS.get(i).id().equals(columna)) {
                return i;
            }
        }
        return 0;
    }

    /** JSON con una clave por línea: los diffs de git quedan legibles. */
    private static String bonito(Map<String, Object> m) {
        StringBuilder b = new StringBuilder("{\n");
        int i = 0;
        for (Map.Entry<String, Object> e : m.entrySet()) {
            b.append("  ").append(Json.escribir(e.getKey())).append(": ").append(Json.escribir(e.getValue()));
            b.append(++i < m.size() ? ",\n" : "\n");
        }
        return b.append("}\n").toString();
    }
}
