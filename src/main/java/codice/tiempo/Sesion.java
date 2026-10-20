package codice.tiempo;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Un rato de trabajo: un pomodoro de foco o un tramo en que se estuvo escribiendo en el proyecto. */
public record Sesion(LocalDateTime inicio, LocalDateTime fin, String proyecto, String notaId, Tipo tipo) {
    public enum Tipo { FOCO, ACTIVO }

    public Sesion {
        if (fin.isBefore(inicio)) {
            throw new IllegalArgumentException("La sesión termina antes de empezar");
        }
        proyecto = proyecto == null ? "" : proyecto;
        notaId = notaId == null ? "" : notaId;
    }

    public Duration duracion() {
        return Duration.between(inicio, fin);
    }

    Map<String, Object> aMapa() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("inicio", inicio.toString());
        m.put("fin", fin.toString());
        m.put("proyecto", proyecto);
        m.put("nota", notaId);
        m.put("tipo", tipo.name());
        return m;
    }

    static Sesion deMapa(Map<?, ?> m) {
        return new Sesion(LocalDateTime.parse(String.valueOf(m.get("inicio"))),
                LocalDateTime.parse(String.valueOf(m.get("fin"))), texto(m.get("proyecto")),
                texto(m.get("nota")), Tipo.valueOf(String.valueOf(m.get("tipo"))));
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString();
    }
}
