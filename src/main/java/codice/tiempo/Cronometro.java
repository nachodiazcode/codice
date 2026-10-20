package codice.tiempo;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Un cronómetro de verdad: empieza, pausa, marca vueltas y se reinicia. La hora entra como argumento. */
public final class Cronometro {
    /** Una vuelta: lo que duró desde la anterior y el total acumulado. */
    public record Vuelta(int numero, Duration parcial, Duration total) {
    }

    private final List<Vuelta> vueltas = new ArrayList<>();
    private Instant reinicio;
    private Duration acumulado = Duration.ZERO;
    private boolean corriendo;
    private Duration ultimoCorte = Duration.ZERO;

    public boolean corriendo() {
        return corriendo;
    }

    public boolean vacio() {
        return !corriendo && acumulado.isZero() && vueltas.isEmpty();
    }

    public void iniciar(Instant ahora) {
        if (!corriendo) {
            reinicio = ahora;
            corriendo = true;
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

    /** Marca una vuelta; solo vale mientras corre. */
    public Vuelta vuelta(Instant ahora) {
        if (!corriendo) {
            return null;
        }
        Duration total = transcurrido(ahora);
        Vuelta v = new Vuelta(vueltas.size() + 1, total.minus(ultimoCorte), total);
        ultimoCorte = total;
        vueltas.add(v);
        return v;
    }

    public void reiniciar() {
        vueltas.clear();
        acumulado = Duration.ZERO;
        ultimoCorte = Duration.ZERO;
        corriendo = false;
        reinicio = null;
    }

    public List<Vuelta> vueltas() {
        return Collections.unmodifiableList(vueltas);
    }

    /** La vuelta más corta y la más larga (números), o 0 si hay menos de dos. */
    public int mejor() {
        return extremo(true);
    }

    public int peor() {
        return extremo(false);
    }

    private int extremo(boolean menor) {
        if (vueltas.size() < 2) {
            return 0;
        }
        Vuelta elegida = vueltas.get(0);
        for (Vuelta v : vueltas) {
            if (menor ? v.parcial().compareTo(elegida.parcial()) < 0 : v.parcial().compareTo(elegida.parcial()) > 0) {
                elegida = v;
            }
        }
        return elegida.numero();
    }

    /** «00:07.4» o «1:02:03.4»: décimas siempre, horas solo si hacen falta. */
    public static String formato(Duration d) {
        long decimas = Math.max(0, d.toMillis() / 100);
        long segundos = decimas / 10;
        long h = segundos / 3600;
        long m = segundos % 3600 / 60;
        long s = segundos % 60;
        String base = h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
        return base + "." + decimas % 10;
    }
}
