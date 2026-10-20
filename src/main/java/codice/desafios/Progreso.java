package codice.desafios;

import codice.comun.ArchivoSeguro;
import codice.ia.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

/** Qué desafíos se resolvieron, cuándo y en qué lenguaje; y la racha de días seguidos resolviendo. */
public final class Progreso {
    public record Logro(LocalDate fecha, String lenguaje) {
    }

    private final Path archivo;
    private final Map<String, Logro> resueltos = new LinkedHashMap<>();

    public Progreso(Path archivo) {
        this.archivo = archivo;
    }

    public static Progreso deUsuario() {
        return cargar(Path.of(System.getProperty("user.home"), ".codice", "desafios.json"));
    }

    public static Progreso cargar(Path archivo) {
        Progreso p = new Progreso(archivo);
        if (archivo == null || !Files.isRegularFile(archivo)) {
            return p;
        }
        try {
            Object raiz = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
            if (raiz instanceof Map<?, ?> m && m.get("resueltos") instanceof Map<?, ?> r) {
                for (Map.Entry<?, ?> e : r.entrySet()) {
                    if (e.getValue() instanceof Map<?, ?> v) {
                        try {
                            p.resueltos.put(e.getKey().toString(), new Logro(LocalDate.parse(String.valueOf(v.get("fecha"))),
                                    String.valueOf(v.get("lenguaje"))));
                        } catch (RuntimeException ignorada) {
                            // Un registro roto no borra los demás.
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // Archivo dañado: se empieza de cero.
        }
        return p;
    }

    public boolean resuelto(String id) {
        return resueltos.containsKey(id);
    }

    public int cantidad() {
        return resueltos.size();
    }

    /** Lo marca resuelto (la primera fecha se conserva) y guarda. */
    public void marcar(String id, String lenguaje, LocalDate hoy) {
        resueltos.putIfAbsent(id, new Logro(hoy, lenguaje));
        try {
            guardar();
        } catch (IOException e) {
            // Sin disco, el progreso vive solo en memoria esta vez.
        }
    }

    /** Días seguidos con al menos un desafío resuelto, contando hasta hoy o ayer. */
    public int racha(LocalDate hoy) {
        TreeSet<LocalDate> dias = new TreeSet<>();
        resueltos.values().forEach(l -> dias.add(l.fecha()));
        LocalDate dia = dias.contains(hoy) ? hoy : hoy.minusDays(1);
        int racha = 0;
        while (dias.contains(dia)) {
            racha++;
            dia = dia.minusDays(1);
        }
        return racha;
    }

    public void guardar() throws IOException {
        if (archivo == null) {
            return;
        }
        Map<String, Object> r = new LinkedHashMap<>();
        resueltos.forEach((id, l) -> {
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("fecha", l.fecha().toString());
            v.put("lenguaje", l.lenguaje());
            r.put(id, v);
        });
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("resueltos", r);
        Files.createDirectories(archivo.toAbsolutePath().getParent());
        ArchivoSeguro.escribir(archivo, Json.escribir(raiz));
    }
}
