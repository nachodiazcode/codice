package codice.tiempo;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Una nota con fecha: lo que hay que hacer, cuándo se creó y, si corre prisa, cuándo se entrega. */
public record Nota(String id, String titulo, String texto, LocalDateTime creada, LocalDateTime entrega,
                   String proyecto, boolean hecha, int estimadoMin) {

    public static Nota nueva(String titulo, String texto, LocalDateTime entrega, String proyecto, int estimadoMin,
                             LocalDateTime ahora) {
        return new Nota(UUID.randomUUID().toString().substring(0, 8), titulo.strip(), texto == null ? "" : texto.strip(),
                ahora, entrega, proyecto == null ? "" : proyecto, false, Math.max(0, estimadoMin));
    }

    public Nota conHecha(boolean valor) {
        return new Nota(id, titulo, texto, creada, entrega, proyecto, valor, estimadoMin);
    }

    public Nota editada(String nuevoTitulo, String nuevoTexto, LocalDateTime nuevaEntrega, int nuevoEstimado) {
        return new Nota(id, nuevoTitulo.strip(), nuevoTexto == null ? "" : nuevoTexto.strip(), creada, nuevaEntrega,
                proyecto, hecha, Math.max(0, nuevoEstimado));
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("titulo", titulo);
        m.put("texto", texto);
        m.put("creada", creada.toString());
        m.put("entrega", entrega == null ? null : entrega.toString());
        m.put("proyecto", proyecto);
        m.put("hecha", hecha);
        m.put("estimadoMin", estimadoMin);
        return m;
    }

    static Nota deMapa(Map<?, ?> m) {
        String titulo = texto(m.get("titulo"));
        if (titulo.isBlank()) {
            throw new IllegalArgumentException("Nota sin título");
        }
        return new Nota(texto(m.get("id")).isBlank() ? UUID.randomUUID().toString().substring(0, 8) : texto(m.get("id")),
                titulo, texto(m.get("texto")), LocalDateTime.parse(texto(m.get("creada"))),
                m.get("entrega") == null ? null : LocalDateTime.parse(texto(m.get("entrega"))),
                texto(m.get("proyecto")), Boolean.TRUE.equals(m.get("hecha")),
                m.get("estimadoMin") instanceof Number n ? Math.max(0, n.intValue()) : 0);
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
