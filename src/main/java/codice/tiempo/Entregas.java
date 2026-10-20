package codice.tiempo;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Cuándo se entrega cada nota: cuánto falta, cómo decirlo y cuándo avisar. */
public final class Entregas {
    public enum Estado { HECHA, SIN_FECHA, VENCIDA, HOY, PRONTA, FUTURA }

    /** Un aviso a mostrar una sola vez: la clave cambia cuando cambia la fecha o el umbral. */
    public record Aviso(String clave, String texto, Nota nota) {
    }

    private static final Locale ES = new Locale("es");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE d MMM", ES);
    private static final Duration[] UMBRALES = {Duration.ofHours(24), Duration.ofHours(3), Duration.ofMinutes(30)};
    private static final String[] NOMBRES = {"24 h", "3 h", "30 min"};

    private Entregas() {
    }

    public static Estado estado(Nota nota, LocalDateTime ahora) {
        if (nota.hecha()) {
            return Estado.HECHA;
        }
        if (nota.entrega() == null) {
            return Estado.SIN_FECHA;
        }
        if (!nota.entrega().isAfter(ahora)) {
            return Estado.VENCIDA;
        }
        if (nota.entrega().toLocalDate().equals(ahora.toLocalDate())) {
            return Estado.HOY;
        }
        return Duration.between(ahora, nota.entrega()).compareTo(Duration.ofHours(48)) <= 0 ? Estado.PRONTA : Estado.FUTURA;
    }

    /** «vence en 3 h 20 min», «vence mañana 10:00», «venció hace 2 días», «» si no tiene fecha. */
    public static String restante(Nota nota, LocalDateTime ahora) {
        if (nota.entrega() == null) {
            return "";
        }
        LocalDateTime e = nota.entrega();
        if (!e.isAfter(ahora)) {
            Duration pasado = Duration.between(e, ahora);
            if (pasado.toHours() < 1) {
                return "venció hace " + Math.max(1, pasado.toMinutes()) + " min";
            }
            if (pasado.toHours() < 24) {
                return "venció hace " + pasado.toHours() + " h";
            }
            long dias = pasado.toDays();
            return "venció hace " + dias + (dias == 1 ? " día" : " días");
        }
        Duration falta = Duration.between(ahora, e);
        LocalDate hoy = ahora.toLocalDate();
        if (falta.toHours() < 1) {
            return "vence en " + Math.max(1, falta.toMinutes()) + " min";
        }
        if (e.toLocalDate().equals(hoy)) {
            return "vence en " + falta.toHours() + " h " + String.format("%02d", falta.toMinutes() % 60) + " min";
        }
        if (e.toLocalDate().equals(hoy.plusDays(1))) {
            return "vence mañana " + e.format(HORA);
        }
        if (falta.toDays() < 7) {
            return "vence el " + e.format(DIA).replace(".", "") + " " + e.format(HORA);
        }
        return "vence el " + e.format(DIA).replace(".", "");
    }

    /** Los avisos que corresponden ahora: a 24 h, 3 h y 30 min de la entrega, y cuando se pasó. */
    public static List<Aviso> avisos(List<Nota> notas, LocalDateTime ahora) {
        List<Aviso> avisos = new ArrayList<>();
        for (Nota n : notas) {
            if (n.hecha() || n.entrega() == null) {
                continue;
            }
            Duration falta = Duration.between(ahora, n.entrega());
            if (falta.isNegative() || falta.isZero()) {
                if (falta.negated().compareTo(Duration.ofHours(24)) <= 0) {
                    avisos.add(new Aviso("vencida:" + n.id() + ":" + n.entrega(), "Venció: " + n.titulo()
                            + " (" + restante(n, ahora) + ")", n));
                }
                continue;
            }
            for (int i = UMBRALES.length - 1; i >= 0; i--) {
                if (falta.compareTo(UMBRALES[i]) <= 0) {
                    avisos.add(new Aviso("entrega:" + n.id() + ":" + n.entrega() + ":" + NOMBRES[i],
                            "Entrega pronta: " + n.titulo() + " (" + restante(n, ahora) + ")", n));
                    break;
                }
            }
        }
        return avisos;
    }
}
