package codice.pizarra;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Una historia de usuario. Cada una vive en su propio archivo, así dos personas
 * que editan historias distintas nunca chocan al sincronizar.
 */
public record Historia(
        String id,
        String titulo,
        String descripcion,
        int puntos,
        String responsable,
        LocalDate vence,
        String columna,
        double orden,
        String autor,
        Instant actualizada) {

    public Historia {
        titulo = titulo == null ? "" : titulo.strip();
        descripcion = descripcion == null ? "" : descripcion;
        responsable = responsable == null ? "" : responsable.strip();
        columna = columna == null || Pizarra.columna(columna) == null ? Pizarra.COLUMNAS.get(0).id() : columna;
        autor = autor == null ? "" : autor;
        actualizada = actualizada == null ? Instant.EPOCH : actualizada;
    }

    public Historia mover(String nuevaColumna, double nuevoOrden, String quien) {
        return new Historia(id, titulo, descripcion, puntos, responsable, vence, nuevaColumna, nuevoOrden,
                quien, Instant.now());
    }

    public boolean hecha() {
        return Pizarra.COLUMNAS.get(Pizarra.COLUMNAS.size() - 1).id().equals(columna);
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("titulo", titulo);
        m.put("descripcion", descripcion);
        m.put("puntos", puntos);
        m.put("responsable", responsable);
        m.put("vence", vence == null ? "" : vence.toString());
        m.put("columna", columna);
        m.put("orden", orden);
        m.put("autor", autor);
        m.put("actualizada", actualizada.toString());
        return m;
    }

    static Historia deMapa(Map<?, ?> m) {
        String vence = texto(m.get("vence"));
        LocalDate fecha = null;
        if (!vence.isBlank()) {
            try {
                fecha = LocalDate.parse(vence);
            } catch (RuntimeException ignored) {
                // Una fecha rota se trata como sin fecha.
            }
        }
        Instant cuando = Instant.EPOCH;
        try {
            cuando = Instant.parse(texto(m.get("actualizada")));
        } catch (RuntimeException ignored) {
            // Sin hora válida queda como la más antigua.
        }
        return new Historia(texto(m.get("id")), texto(m.get("titulo")), texto(m.get("descripcion")),
                numero(m.get("puntos")), texto(m.get("responsable")), fecha, texto(m.get("columna")),
                m.get("orden") instanceof Number n ? n.doubleValue() : 0, texto(m.get("autor")), cuando);
    }

    private static String texto(Object o) {
        return o == null ? "" : o.toString();
    }

    private static int numero(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }
}
