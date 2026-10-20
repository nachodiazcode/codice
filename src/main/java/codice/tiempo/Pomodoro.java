package codice.tiempo;

import java.time.Duration;
import java.time.Instant;

/**
 * El reloj pomodoro, sin interfaz: foco, pausa corta y pausa larga cada tantos focos. Recibe la hora como
 * argumento, así que se prueba sin esperar.
 */
public final class Pomodoro {
    public enum Fase { INACTIVO, FOCO, PAUSA_CORTA, PAUSA_LARGA }

    /** Minutos de cada fase y cada cuántos focos toca la pausa larga. */
    public record Ajustes(int focoMin, int cortaMin, int largaMin, int cadaCiclos, boolean autoSiguiente) {
        public static final Ajustes ESTANDAR = new Ajustes(25, 5, 15, 4, true);

        public Ajustes {
            focoMin = Math.max(1, Math.min(180, focoMin));
            cortaMin = Math.max(1, Math.min(60, cortaMin));
            largaMin = Math.max(1, Math.min(120, largaMin));
            cadaCiclos = Math.max(2, Math.min(12, cadaCiclos));
        }
    }

    /** Lo que pasó al cerrar una fase; {@code trabajado} solo cuenta si la fase era de foco. */
    public record Evento(Fase terminada, Fase siguiente, Duration duracion, boolean completa) {
    }

    private Ajustes ajustes;
    private Fase fase = Fase.INACTIVO;
    private boolean corriendo;
    private Instant reinicio;
    private Duration acumulado = Duration.ZERO;
    private int focosCompletados;

    public Pomodoro(Ajustes ajustes) {
        this.ajustes = ajustes == null ? Ajustes.ESTANDAR : ajustes;
    }

    public Ajustes ajustes() {
        return ajustes;
    }

    public void ajustes(Ajustes nuevos) {
        ajustes = nuevos == null ? Ajustes.ESTANDAR : nuevos;
    }

    public Fase fase() {
        return fase;
    }

    public boolean corriendo() {
        return corriendo;
    }

    public int focosCompletados() {
        return focosCompletados;
    }

    /** Qué foco es dentro de la tanda (1 a cadaCiclos). */
    public int focoActual() {
        int hechos = focosCompletados % ajustes.cadaCiclos();
        return fase == Fase.FOCO ? hechos + 1 : Math.max(1, hechos);
    }

    public Duration duracionDeFase(Fase f) {
        return switch (f) {
            case FOCO -> Duration.ofMinutes(ajustes.focoMin());
            case PAUSA_CORTA -> Duration.ofMinutes(ajustes.cortaMin());
            case PAUSA_LARGA -> Duration.ofMinutes(ajustes.largaMin());
            case INACTIVO -> Duration.ZERO;
        };
    }

    /** Empieza un foco nuevo, o continúa la fase que estaba en pausa. */
    public void iniciar(Instant ahora) {
        if (fase == Fase.INACTIVO) {
            fase = Fase.FOCO;
            acumulado = Duration.ZERO;
        }
        if (!corriendo) {
            corriendo = true;
            reinicio = ahora;
        }
    }

    /** Continúa una fase en pausa. */
    public void reanudar(Instant ahora) {
        if (fase != Fase.INACTIVO && !corriendo) {
            corriendo = true;
            reinicio = ahora;
        }
    }

    public void pausar(Instant ahora) {
        if (corriendo) {
            acumulado = acumulado.plus(Duration.between(reinicio, ahora));
            corriendo = false;
        }
    }

    public Duration transcurrido(Instant ahora) {
        Duration total = corriendo ? acumulado.plus(Duration.between(reinicio, ahora)) : acumulado;
        return total.isNegative() ? Duration.ZERO : total;
    }

    public Duration restante(Instant ahora) {
        Duration r = duracionDeFase(fase).minus(transcurrido(ahora));
        return r.isNegative() ? Duration.ZERO : r;
    }

    /** Hay que llamarlo seguido (cada segundo): cierra la fase si ya se cumplió el tiempo. */
    public Evento tick(Instant ahora) {
        if (!corriendo || fase == Fase.INACTIVO) {
            return null;
        }
        if (transcurrido(ahora).compareTo(duracionDeFase(fase)) < 0) {
            return null;
        }
        return cerrarFase(ahora, true);
    }

    /** Pasa a la fase siguiente sin esperar; si era un foco, lo trabajado hasta ahora queda en el evento. */
    public Evento saltar(Instant ahora) {
        if (fase == Fase.INACTIVO) {
            return null;
        }
        return cerrarFase(ahora, false);
    }

    /** Para todo. Si había un foco a medias devuelve lo trabajado para que no se pierda. */
    public Evento detener(Instant ahora) {
        if (fase == Fase.INACTIVO) {
            return null;
        }
        Duration hecho = transcurrido(ahora);
        Fase terminada = fase;
        fase = Fase.INACTIVO;
        corriendo = false;
        acumulado = Duration.ZERO;
        return new Evento(terminada, Fase.INACTIVO, hecho, false);
    }

    private Evento cerrarFase(Instant ahora, boolean completa) {
        Fase terminada = fase;
        Duration hecho = completa ? duracionDeFase(terminada) : transcurrido(ahora);
        Fase siguiente;
        if (terminada == Fase.FOCO) {
            if (completa) {
                focosCompletados++;
            }
            siguiente = completa && focosCompletados % ajustes.cadaCiclos() == 0 ? Fase.PAUSA_LARGA : Fase.PAUSA_CORTA;
        } else {
            siguiente = Fase.FOCO;
        }
        fase = siguiente;
        acumulado = Duration.ZERO;
        corriendo = ajustes.autoSiguiente();
        reinicio = ahora;
        return new Evento(terminada, siguiente, hecho, completa);
    }
}
