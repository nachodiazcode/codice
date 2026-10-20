package codice.notas;

import codice.comun.ArchivoSeguro;
import codice.ia.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * El cuaderno de notas: un mini Evernote local. Todo en un archivo de texto legible (~/.codice/cuaderno.json),
 * sin nube y sin cuenta. Busca sin importar mayúsculas ni tildes.
 */
public final class Cuaderno {
    public static final int MAXIMO_ETIQUETAS = 12;

    private final Path archivo;
    private final List<Apunte> apuntes = new ArrayList<>();

    public Cuaderno(Path archivo) {
        this.archivo = archivo;
    }

    public static Cuaderno deUsuario() {
        return cargar(Path.of(System.getProperty("user.home"), ".codice", "cuaderno.json"));
    }

    public static Cuaderno enMemoria() {
        return new Cuaderno(null);
    }

    public static Cuaderno cargar(Path archivo) {
        Cuaderno c = new Cuaderno(archivo);
        if (archivo == null || !Files.isRegularFile(archivo)) {
            return c;
        }
        try {
            Object raiz = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
            if (raiz instanceof Map<?, ?> mapa && mapa.get("notas") instanceof List<?> lista) {
                for (Object o : lista) {
                    try {
                        if (o instanceof Map<?, ?> m) {
                            c.apuntes.add(Apunte.deMapa(m));
                        }
                    } catch (RuntimeException e) {
                        // Una nota rota no tumba el cuaderno entero.
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // Archivo dañado: se empieza vacío; el original sigue en disco hasta el próximo guardado.
        }
        return c;
    }

    public List<Apunte> todos() {
        return List.copyOf(apuntes);
    }

    public Apunte buscar(String id) {
        for (Apunte a : apuntes) {
            if (a.id().equals(id)) {
                return a;
            }
        }
        return null;
    }

    /** Crea una nota vacía y la deja en el cuaderno. */
    public Apunte crear(LocalDateTime ahora) {
        Apunte a = Apunte.nuevo(ahora);
        apuntes.add(a);
        return a;
    }

    /** Agrega la nota o reemplaza la que tiene el mismo id. */
    public void guardar(Apunte apunte) {
        for (int i = 0; i < apuntes.size(); i++) {
            if (apuntes.get(i).id().equals(apunte.id())) {
                apuntes.set(i, apunte);
                return;
            }
        }
        apuntes.add(apunte);
    }

    public void borrar(String id) {
        apuntes.removeIf(a -> a.id().equals(id));
    }

    /** Lo que coincide con la búsqueda y la etiqueta; las fijadas primero y luego las más recientes. */
    public List<Apunte> consultar(String consulta, String etiqueta) {
        String q = plano(consulta == null ? "" : consulta).strip();
        String tag = etiqueta == null || etiqueta.isBlank() ? null : plano(etiqueta);
        List<Apunte> salida = new ArrayList<>();
        for (Apunte a : apuntes) {
            if (tag != null && a.etiquetas().stream().noneMatch(e -> plano(e).equals(tag))) {
                continue;
            }
            if (!q.isEmpty() && !coincide(a, q)) {
                continue;
            }
            salida.add(a);
        }
        salida.sort(Comparator.comparing(Apunte::fijado).reversed().thenComparing(Apunte::modificado, Comparator.reverseOrder()));
        return salida;
    }

    private static boolean coincide(Apunte a, String q) {
        String pajar = plano(a.titulo() + "\n" + a.texto() + "\n" + String.join(" ", a.etiquetas()));
        for (String palabra : q.split("\\s+")) {
            if (!pajar.contains(palabra)) {
                return false;
            }
        }
        return true;
    }

    /** Las etiquetas con cuántas notas las usan, de más a menos. */
    public Map<String, Integer> etiquetas() {
        Map<String, Integer> cuenta = new LinkedHashMap<>();
        for (Apunte a : apuntes) {
            for (String e : a.etiquetas()) {
                cuenta.merge(e, 1, Integer::sum);
            }
        }
        Map<String, Integer> orden = new LinkedHashMap<>();
        cuenta.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).forEach(e -> orden.put(e.getKey(), e.getValue()));
        return orden;
    }

    /** «#Trabajo, urgente  ideas» → [trabajo, urgente, ideas]. */
    public static List<String> parsearEtiquetas(String texto) {
        LinkedHashSet<String> unicas = new LinkedHashSet<>();
        if (texto != null) {
            for (String parte : texto.split("[,;\\s]+")) {
                String limpia = parte.replaceFirst("^#+", "").strip().toLowerCase(Locale.ROOT);
                if (!limpia.isEmpty() && limpia.length() <= 30) {
                    unicas.add(limpia);
                }
                if (unicas.size() >= MAXIMO_ETIQUETAS) {
                    break;
                }
            }
        }
        return List.copyOf(unicas);
    }

    public static String plano(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** La nota como Markdown, lista para guardar o pegar. */
    public static String aMarkdown(Apunte a) {
        StringBuilder sb = new StringBuilder("# ").append(a.nombre()).append("\n\n");
        sb.append(a.texto().strip()).append('\n');
        if (!a.etiquetas().isEmpty()) {
            sb.append("\n");
            a.etiquetas().forEach(e -> sb.append('#').append(e).append(' '));
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Un nombre de archivo seguro a partir del título. */
    public static String nombreDeArchivo(Apunte a) {
        String base = plano(a.nombre()).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        return (base.isEmpty() ? "nota" : base.length() > 50 ? base.substring(0, 50) : base) + ".md";
    }

    public void guardarEnDisco() throws IOException {
        if (archivo == null) {
            return;
        }
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("version", 1);
        List<Object> lista = new ArrayList<>();
        apuntes.forEach(a -> lista.add(a.aMapa()));
        raiz.put("notas", lista);
        Path carpeta = archivo.toAbsolutePath().getParent();
        Files.createDirectories(carpeta);
        ArchivoSeguro.escribir(archivo, Json.escribir(raiz));
    }
}
