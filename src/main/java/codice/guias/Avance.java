package codice.guias;

import codice.comun.ArchivoSeguro;
import codice.ia.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Qué pasos hizo la persona en cada guía, el último que vio y los datos que escribió. En ~/.codice/guias.json. */
public final class Avance {
    private final Path archivo;
    private final Map<String, Set<Integer>> hechos = new LinkedHashMap<>();
    private final Map<String, Integer> ultimo = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> datos = new LinkedHashMap<>();

    private Avance(Path archivo) {
        this.archivo = archivo;
    }

    public static Avance deUsuario() {
        return cargar(Path.of(System.getProperty("user.home"), ".codice", "guias.json"));
    }

    public static Avance enMemoria() {
        return new Avance(null);
    }

    @SuppressWarnings("unchecked")
    public static Avance cargar(Path archivo) {
        Avance a = new Avance(archivo);
        try {
            if (archivo != null && Files.isRegularFile(archivo)) {
                Object raiz = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
                if (raiz instanceof Map<?, ?> m && m.get("guias") instanceof Map<?, ?> guias) {
                    for (Map.Entry<?, ?> e : guias.entrySet()) {
                        String id = String.valueOf(e.getKey());
                        if (!(e.getValue() instanceof Map<?, ?> g)) {
                            continue;
                        }
                        Set<Integer> pasos = new TreeSet<>();
                        if (g.get("hechos") instanceof List<?> lista) {
                            for (Object x : lista) {
                                if (x instanceof Number n) {
                                    pasos.add(n.intValue());
                                }
                            }
                        }
                        a.hechos.put(id, pasos);
                        if (g.get("ultimo") instanceof Number n) {
                            a.ultimo.put(id, n.intValue());
                        }
                        if (g.get("datos") instanceof Map<?, ?> d) {
                            Map<String, String> valores = new LinkedHashMap<>();
                            d.forEach((k, v) -> valores.put(String.valueOf(k), String.valueOf(v)));
                            a.datos.put(id, valores);
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            // Archivo dañado: se empieza de cero sin perder la guía.
        }
        return a;
    }

    public boolean hecho(String guia, int paso) {
        return hechos.getOrDefault(guia, Set.of()).contains(paso);
    }

    public void marcar(String guia, int paso, boolean valor) {
        Set<Integer> pasos = hechos.computeIfAbsent(guia, k -> new TreeSet<>());
        if (valor) {
            pasos.add(paso);
        } else {
            pasos.remove(paso);
        }
    }

    public int cuantos(String guia) {
        return hechos.getOrDefault(guia, Set.of()).size();
    }

    public int ultimo(String guia) {
        return ultimo.getOrDefault(guia, 0);
    }

    public void ultimo(String guia, int paso) {
        ultimo.put(guia, paso);
    }

    public Map<String, String> datos(String guia) {
        return datos.computeIfAbsent(guia, k -> new LinkedHashMap<>());
    }

    public void guardar() throws IOException {
        if (archivo == null) {
            return;
        }
        Map<String, Object> guias = new LinkedHashMap<>();
        Set<String> ids = new TreeSet<>();
        ids.addAll(hechos.keySet());
        ids.addAll(ultimo.keySet());
        ids.addAll(datos.keySet());
        for (String id : ids) {
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("hechos", List.copyOf(hechos.getOrDefault(id, Set.of())));
            g.put("ultimo", ultimo.getOrDefault(id, 0));
            g.put("datos", datos.getOrDefault(id, Map.of()));
            guias.put(id, g);
        }
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("version", 1);
        raiz.put("guias", guias);
        ArchivoSeguro.escribir(archivo, Json.escribir(raiz));
    }
}
