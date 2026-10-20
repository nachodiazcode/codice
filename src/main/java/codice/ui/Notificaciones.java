package codice.ui;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Las notificaciones de esta sesión: cambios de la pizarra, vencimientos y avisos de Códice. */
final class Notificaciones {
    record Nota(String texto, LocalDateTime cuando, Runnable accion) {
    }

    private static final int MAXIMO = 60;
    private final List<Nota> notas = new ArrayList<>();
    private final Set<String> vistas = new HashSet<>();
    private final List<Runnable> oyentes = new ArrayList<>();
    private int sinLeer;

    void alCambiar(Runnable oyente) {
        oyentes.add(oyente);
    }

    void agregar(String texto, Runnable accion) {
        notas.add(0, new Nota(texto, LocalDateTime.now(), accion));
        while (notas.size() > MAXIMO) {
            notas.remove(notas.size() - 1);
        }
        sinLeer++;
        oyentes.forEach(Runnable::run);
    }

    /** Igual que agregar, pero cada clave avisa una sola vez (por ejemplo, un vencimiento por día). */
    void agregarUnaVez(String clave, String texto, Runnable accion) {
        if (vistas.add(clave)) {
            agregar(texto, accion);
        }
    }

    List<Nota> notas() {
        return List.copyOf(notas);
    }

    int sinLeer() {
        return sinLeer;
    }

    void leidas() {
        if (sinLeer != 0) {
            sinLeer = 0;
            oyentes.forEach(Runnable::run);
        }
    }

    void limpiar() {
        notas.clear();
        sinLeer = 0;
        oyentes.forEach(Runnable::run);
    }
}
