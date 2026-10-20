package codice.ui;

import codice.pizarra.Historia;
import codice.pizarra.Pizarra;
import codice.pizarra.Sincronia;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Mantiene la pizarra del proyecto al día: guarda, sincroniza en segundo plano
 * (después de cada cambio y cada pocos minutos) y avisa lo que hicieron los demás.
 * Todo el trabajo con git va en un solo hilo, en orden.
 */
final class ServicioPizarra {
    private final Notificaciones notificaciones;
    private final Runnable abrirPizarra;
    private final Runnable abrirEquipo;
    private volatile List<Pizarra.Mensaje> mensajes = List.of();
    private volatile java.util.Set<String> mensajesVistos = java.util.Set.of();
    private final ExecutorService hilo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "codice-pizarra");
        t.setDaemon(true);
        return t;
    });
    private final List<Runnable> oyentes = new ArrayList<>();
    private final Timer pronto = new Timer(2500, e -> sincronizar());
    private final Timer cadaRato = new Timer(3 * 60_000, e -> sincronizar());
    private volatile Sincronia sincronia;
    private volatile Pizarra pizarra;
    private volatile Map<String, Historia> foto = Map.of();
    private volatile String estado = "Abre una carpeta para usar la pizarra.";
    private volatile boolean compartida;
    private volatile String yo = "";
    private Path proyecto;

    ServicioPizarra(Notificaciones notificaciones, Runnable abrirPizarra, Runnable abrirEquipo) {
        this.notificaciones = notificaciones;
        this.abrirPizarra = abrirPizarra;
        this.abrirEquipo = abrirEquipo;
        pronto.setRepeats(false);
        cadaRato.start();
    }

    void alCambiar(Runnable oyente) {
        oyentes.add(oyente);
    }

    /**
     * Cambia de proyecto. Si el equipo ya usa la pizarra (existe la rama), la prepara y trae lo último
     * para avisar vencimientos y cambios. Si no, espera a que alguien la abra: así no se crea
     * nada en repositorios que no la usan.
     */
    void usar(Path carpeta) {
        if (carpeta == null || carpeta.equals(proyecto)) {
            return;
        }
        proyecto = carpeta;
        Sincronia s = new Sincronia(carpeta);
        sincronia = s;
        pizarra = null;
        foto = Map.of();
        mensajes = List.of();
        mensajesVistos = java.util.Set.of();
        estado = "La pizarra de este proyecto no está activa.";
        hilo.execute(() -> {
            if (s.enUso()) {
                activar(s);
            }
        });
    }

    /** Abre (o crea) la pizarra del proyecto actual. */
    void activar() {
        Sincronia s = sincronia;
        if (s != null && pizarra == null) {
            hilo.execute(() -> {
                if (pizarra == null) {
                    activar(s);
                }
            });
        }
    }

    private void activar(Sincronia s) {
        try {
            Pizarra p = new Pizarra(s.preparar());
            if (sincronia != s) {
                return;
            }
            yo = s.yo();
            pizarra = p;
            foto = p.porId();
            mensajes = p.mensajes();
            mensajesVistos = ids(mensajes);
            trabajarSincronia(s, p, false);
        } catch (Exception e) {
            estado = "No pude preparar la pizarra: " + e.getMessage();
            avisar();
        }
    }

    boolean lista() {
        return pizarra != null;
    }

    /** Hay un proyecto abierto (con o sin pizarra activa). */
    boolean hayProyecto() {
        return sincronia != null;
    }

    List<Pizarra.Mensaje> mensajes() {
        return mensajes;
    }

    /** Escribe un mensaje al equipo y lo comparte en la próxima sincronía (en 2,5 segundos). */
    void enviar(String texto) {
        Pizarra p = pizarra;
        if (p == null || texto == null || texto.isBlank()) {
            return;
        }
        hilo.execute(() -> {
            try {
                Pizarra.Mensaje m = p.escribir(yo, texto);
                java.util.Set<String> vistos = new java.util.HashSet<>(mensajesVistos);
                vistos.add(m.id());
                mensajesVistos = vistos;
                mensajes = p.mensajes();
            } catch (Exception e) {
                estado = "No pude guardar el mensaje: " + e.getMessage();
            }
            avisar();
        });
        SwingUtilities.invokeLater(pronto::restart);
    }

    private static java.util.Set<String> ids(List<Pizarra.Mensaje> lista) {
        java.util.Set<String> salida = new java.util.HashSet<>();
        for (Pizarra.Mensaje m : lista) {
            salida.add(m.id());
        }
        return salida;
    }

    Pizarra pizarra() {
        return pizarra;
    }

    String estado() {
        return estado;
    }

    boolean compartida() {
        return compartida;
    }

    String yo() {
        return yo;
    }

    void guardar(Historia h) {
        Pizarra p = pizarra;
        if (p == null) {
            return;
        }
        hilo.execute(() -> {
            try {
                p.guardar(h);
                foto = p.porId();
            } catch (Exception e) {
                estado = "No pude guardar " + h.id() + ": " + e.getMessage();
            }
            avisar();
        });
        SwingUtilities.invokeLater(pronto::restart);
    }

    void borrar(String id) {
        Pizarra p = pizarra;
        if (p == null) {
            return;
        }
        hilo.execute(() -> {
            try {
                p.borrar(id);
                foto = p.porId();
            } catch (Exception e) {
                estado = "No pude borrar " + id + ": " + e.getMessage();
            }
            avisar();
        });
        SwingUtilities.invokeLater(pronto::restart);
    }

    void sprint(String nombre, LocalDate fin) {
        Pizarra p = pizarra;
        if (p == null) {
            return;
        }
        hilo.execute(() -> {
            try {
                p.sprint(nombre, fin);
            } catch (Exception e) {
                estado = "No pude guardar el sprint: " + e.getMessage();
            }
            avisar();
        });
        SwingUtilities.invokeLater(pronto::restart);
    }

    /** Una historia nueva con id al azar, firmada por quien usa Códice. */
    Historia nueva(String titulo, String columna, double orden) {
        return new Historia(Pizarra.nuevoId(), titulo, "", 0, "", null, columna, orden, yo, Instant.now());
    }

    void sincronizar() {
        Sincronia s = sincronia;
        Pizarra p = pizarra;
        if (s == null || p == null) {
            return;
        }
        hilo.execute(() -> trabajarSincronia(s, p, true));
    }

    private void trabajarSincronia(Sincronia s, Pizarra p, boolean contarCambios) {
        estado = "Sincronizando…";
        avisar();
        Map<String, Historia> antes = foto;
        Sincronia.Resultado r = s.sincronizar();
        if (sincronia != s) {
            return;
        }
        compartida = r.compartida();
        Map<String, Historia> despues = p.porId();
        foto = despues;
        estado = r.ok() ? r.mensaje() + " · " + java.time.LocalTime.now().withNano(0).withSecond(0)
                : "No se pudo sincronizar: " + r.mensaje();
        List<String> cambios = contarCambios ? Pizarra.diferencias(antes, despues, yo) : List.of();
        List<Pizarra.Mensaje> todos = p.mensajes();
        List<Pizarra.Mensaje> nuevos = new ArrayList<>();
        for (Pizarra.Mensaje m : todos) {
            if (!mensajesVistos.contains(m.id()) && !m.autor().equalsIgnoreCase(yo)) {
                nuevos.add(m);
            }
        }
        mensajes = todos;
        mensajesVistos = ids(todos);
        List<String> vencen = Pizarra.vencimientos(new ArrayList<>(despues.values()), LocalDate.now());
        String hoy = LocalDate.now().toString();
        SwingUtilities.invokeLater(() -> {
            for (String c : cambios) {
                notificaciones.agregar(c, abrirPizarra);
            }
            for (String v : vencen) {
                notificaciones.agregarUnaVez(hoy + v, v, abrirPizarra);
            }
            for (Pizarra.Mensaje m : nuevos) {
                notificaciones.agregar(m.autor() + ": " + m.texto(), abrirEquipo);
            }
        });
        avisar();
    }

    private void avisar() {
        SwingUtilities.invokeLater(() -> oyentes.forEach(Runnable::run));
    }
}
