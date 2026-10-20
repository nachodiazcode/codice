package codice.tiempo;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Mide solo cuánto se trabaja en cada proyecto: cada pulsación o movimiento del cursor es un «latido» y un
 * tramo sin latidos más largo que la inactividad cierra la sesión. Nadie tiene que pulsar «empezar».
 */
public final class Medidor {
    private final Duration inactividad;
    private final Duration minimo;
    private String proyecto;
    private LocalDateTime inicio;
    private LocalDateTime ultimo;

    public Medidor(Duration inactividad, Duration minimo) {
        this.inactividad = inactividad;
        this.minimo = minimo;
    }

    public static Medidor estandar() {
        return new Medidor(Duration.ofMinutes(2), Duration.ofSeconds(30));
    }

    /** Devuelve las sesiones que se cerraron con este latido (cero o una). */
    public List<Sesion> latido(LocalDateTime ahora, String proyectoActual) {
        List<Sesion> cerradas = new ArrayList<>();
        String p = proyectoActual == null ? "" : proyectoActual;
        if (inicio != null && (!p.equals(proyecto) || Duration.between(ultimo, ahora).compareTo(inactividad) > 0)) {
            cerrar(cerradas);
        }
        if (inicio == null) {
            inicio = ahora;
            proyecto = p;
        }
        if (ultimo == null || ahora.isAfter(ultimo)) {
            ultimo = ahora;
        }
        return cerradas;
    }

    /** Para llamar cada tanto: cierra la sesión si ya pasó el tiempo de inactividad. */
    public List<Sesion> revisar(LocalDateTime ahora) {
        List<Sesion> cerradas = new ArrayList<>();
        if (inicio != null && Duration.between(ultimo, ahora).compareTo(inactividad) > 0) {
            cerrar(cerradas);
        }
        return cerradas;
    }

    /** Al salir de la aplicación o cambiar de carpeta. */
    public List<Sesion> cerrar() {
        List<Sesion> cerradas = new ArrayList<>();
        if (inicio != null) {
            cerrar(cerradas);
        }
        return cerradas;
    }

    /** Lo que lleva la sesión abierta, para mostrarlo en pantalla. */
    public Duration enCurso() {
        return inicio == null ? Duration.ZERO : Duration.between(inicio, ultimo);
    }

    public boolean activo(LocalDateTime ahora) {
        return inicio != null && Duration.between(ultimo, ahora).compareTo(inactividad) <= 0;
    }

    private void cerrar(List<Sesion> salida) {
        if (Duration.between(inicio, ultimo).compareTo(minimo) >= 0) {
            salida.add(new Sesion(inicio, ultimo, proyecto, "", Sesion.Tipo.ACTIVO));
        }
        inicio = null;
        ultimo = null;
        proyecto = null;
    }
}
