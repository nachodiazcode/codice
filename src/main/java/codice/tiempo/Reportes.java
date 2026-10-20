package codice.tiempo;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cuentas de tiempo. Un pomodoro y el tramo en que se estuvo escribiendo pueden coincidir: aquí se unen los
 * intervalos para que esa hora no se cuente dos veces.
 */
public final class Reportes {
    private Reportes() {
    }

    private record Tramo(LocalDateTime desde, LocalDateTime hasta) {
    }

    /** Horas por día de un proyecto (o de todos si es null) entre dos fechas incluidas. */
    public static Map<LocalDate, Duration> porDia(List<Sesion> sesiones, String proyecto, LocalDate desde,
                                                  LocalDate hasta) {
        Map<LocalDate, Duration> salida = new TreeMap<>();
        for (LocalDate dia = desde; !dia.isAfter(hasta); dia = dia.plusDays(1)) {
            salida.put(dia, tiempo(sesiones, proyecto, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay()));
        }
        return salida;
    }

    /** Horas de cada proyecto entre dos fechas incluidas, de más a menos. */
    public static Map<String, Duration> porProyecto(List<Sesion> sesiones, LocalDate desde, LocalDate hasta) {
        List<String> proyectos = new ArrayList<>();
        for (Sesion s : sesiones) {
            if (!proyectos.contains(s.proyecto())) {
                proyectos.add(s.proyecto());
            }
        }
        Map<String, Duration> tiempos = new LinkedHashMap<>();
        for (String p : proyectos) {
            Duration d = tiempo(sesiones, p, desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay());
            if (!d.isZero()) {
                tiempos.put(p, d);
            }
        }
        Map<String, Duration> ordenado = new LinkedHashMap<>();
        tiempos.entrySet().stream().sorted(Map.Entry.<String, Duration>comparingByValue(Comparator.reverseOrder()))
                .forEach(e -> ordenado.put(e.getKey(), e.getValue()));
        return ordenado;
    }

    /** Tiempo total del proyecto en un rango, sin contar dos veces lo que se solapa. */
    public static Duration tiempo(List<Sesion> sesiones, String proyecto, LocalDateTime desde, LocalDateTime hasta) {
        List<Tramo> tramos = new ArrayList<>();
        for (Sesion s : sesiones) {
            if (proyecto != null && !proyecto.equals(s.proyecto())) {
                continue;
            }
            LocalDateTime a = s.inicio().isBefore(desde) ? desde : s.inicio();
            LocalDateTime b = s.fin().isAfter(hasta) ? hasta : s.fin();
            if (b.isAfter(a)) {
                tramos.add(new Tramo(a, b));
            }
        }
        tramos.sort(Comparator.comparing(Tramo::desde));
        Duration total = Duration.ZERO;
        LocalDateTime inicio = null;
        LocalDateTime fin = null;
        for (Tramo t : tramos) {
            if (inicio == null) {
                inicio = t.desde();
                fin = t.hasta();
            } else if (!t.desde().isAfter(fin)) {
                if (t.hasta().isAfter(fin)) {
                    fin = t.hasta();
                }
            } else {
                total = total.plus(Duration.between(inicio, fin));
                inicio = t.desde();
                fin = t.hasta();
            }
        }
        return inicio == null ? total : total.plus(Duration.between(inicio, fin));
    }

    /** Lo trabajado en pomodoros de una nota concreta (sirve para comparar con lo estimado). */
    public static Duration enNota(List<Sesion> sesiones, String notaId) {
        Duration total = Duration.ZERO;
        for (Sesion s : sesiones) {
            if (s.tipo() == Sesion.Tipo.FOCO && notaId.equals(s.notaId())) {
                total = total.plus(s.duracion());
            }
        }
        return total;
    }

    /** Lunes de la semana de esa fecha. */
    public static LocalDate lunes(LocalDate fecha) {
        return fecha.minusDays(fecha.getDayOfWeek().getValue() - 1L);
    }
}
