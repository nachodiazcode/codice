package codice.notas;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Una nota del cuaderno: título, texto libre, etiquetas y fechas. */
public record Apunte(String id, String titulo, String texto, List<String> etiquetas, boolean fijado,
                     LocalDateTime creado, LocalDateTime modificado) {

    public Apunte {
        etiquetas = List.copyOf(etiquetas);
    }

    public static Apunte nuevo(LocalDateTime ahora) {
        return new Apunte(UUID.randomUUID().toString().substring(0, 8), "", "", List.of(), false, ahora, ahora);
    }

    /** El título para mostrar: si está vacío, la primera línea del texto o «Sin título». */
    public String nombre() {
        if (!titulo.isBlank()) {
            return titulo.strip();
        }
        for (String linea : texto.split("\n")) {
            if (!linea.isBlank()) {
                String limpia = linea.strip().replaceFirst("^(#+|[-*]\\s*\\[[ xX]]|[-*])\\s*", "");
                return limpia.length() > 60 ? limpia.substring(0, 59) + "…" : limpia;
            }
        }
        return "Sin título";
    }

    /** Un renglón de vista previa, sin repetir el título. */
    public String vistaPrevia() {
        for (String linea : texto.split("\n")) {
            String l = linea.strip();
            if (!l.isEmpty() && !l.equals(titulo.strip()) && !l.replaceFirst("^(#+|[-*])\\s*", "").equals(nombre())) {
                return l.length() > 90 ? l.substring(0, 89) + "…" : l;
            }
        }
        return "";
    }

    public int palabras() {
        String t = texto.strip();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    public Apunte con(String nuevoTitulo, String nuevoTexto, List<String> nuevasEtiquetas, boolean nuevoFijado,
                      LocalDateTime ahora) {
        return new Apunte(id, nuevoTitulo, nuevoTexto, nuevasEtiquetas, nuevoFijado, creado, ahora);
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("titulo", titulo);
        m.put("texto", texto);
        m.put("etiquetas", new ArrayList<>(etiquetas));
        m.put("fijado", fijado);
        m.put("creado", creado.toString());
        m.put("modificado", modificado.toString());
        return m;
    }

    static Apunte deMapa(Map<?, ?> m) {
        List<String> etiquetas = new ArrayList<>();
        if (m.get("etiquetas") instanceof List<?> lista) {
            for (Object o : lista) {
                if (o != null) {
                    etiquetas.add(o.toString());
                }
            }
        }
        LocalDateTime creado = LocalDateTime.parse(String.valueOf(m.get("creado")));
        Object mod = m.get("modificado");
        return new Apunte(m.get("id") == null ? UUID.randomUUID().toString().substring(0, 8) : m.get("id").toString(),
                m.get("titulo") == null ? "" : m.get("titulo").toString(),
                m.get("texto") == null ? "" : m.get("texto").toString(), etiquetas, Boolean.TRUE.equals(m.get("fijado")),
                creado, mod == null ? creado : LocalDateTime.parse(mod.toString()));
    }
}
