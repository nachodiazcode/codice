package codice.ui;

import codice.tiempo.Almacen;
import codice.tiempo.Entregas;
import codice.tiempo.Finanzas;
import codice.tiempo.Medidor;
import codice.tiempo.Nota;
import codice.tiempo.Pomodoro;
import codice.tiempo.Reportes;
import codice.tiempo.Sesion;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Timer;

/**
 * El corazón de Tiempo dentro de la aplicación: un reloj de un segundo que hace avanzar el pomodoro, cierra las
 * sesiones de trabajo, registra lo hecho y avisa de las entregas. La ventana y la franja solo lo miran.
 */
final class ServicioTiempo {
    private final Almacen almacen;
    private final Pomodoro pomodoro;
    private final Medidor medidor = Medidor.estandar();
    private final Notificaciones notificaciones;
    private final Runnable abrir;
    private final List<Runnable> oyentes = new ArrayList<>();
    private final Timer reloj;
    private String proyecto = "";
    private String proyectoDelFoco = "";
    private String notaActiva = "";
    private long ultimoLatido;
    private int segundos;

    ServicioTiempo(Almacen almacen, Notificaciones notificaciones, Runnable abrir) {
        this.almacen = almacen;
        this.notificaciones = notificaciones;
        this.abrir = abrir;
        this.pomodoro = new Pomodoro(almacen.config().pomodoro());
        reloj = new Timer(1000, e -> tic());
        reloj.setInitialDelay(1000);
        reloj.start();
    }

    Almacen almacen() {
        return almacen;
    }

    Pomodoro pomodoro() {
        return pomodoro;
    }

    String proyecto() {
        return proyecto;
    }

    String nombreProyecto() {
        return almacen.proyecto(proyecto).nombre();
    }

    String notaActiva() {
        return notaActiva;
    }

    void notaActiva(String id) {
        notaActiva = id == null ? "" : id;
        avisarCambio();
    }

    void alCambiar(Runnable oyente) {
        oyentes.add(oyente);
    }

    // ---------------------------------------------------------------- actividad y proyecto

    void proyecto(Path carpeta) {
        registrar(medidor.cerrar());
        proyecto = carpeta == null ? "" : carpeta.toAbsolutePath().normalize().toString();
        avisarCambio();
    }

    /** Cada tecla o movimiento del cursor: así Códice sabe que se está trabajando. */
    void latido() {
        long ahora = System.currentTimeMillis();
        if (ahora - ultimoLatido < 1000) {
            return;
        }
        ultimoLatido = ahora;
        registrar(medidor.latido(LocalDateTime.now(), proyecto));
    }

    // ---------------------------------------------------------------- pomodoro

    void iniciarPomodoro(String notaId) {
        if (pomodoro.fase() == Pomodoro.Fase.INACTIVO) {
            notaActiva = notaId == null ? notaActiva : notaId;
            proyectoDelFoco = proyecto;
        }
        pomodoro.iniciar(Instant.now());
        avisarCambio();
    }

    /** Un solo botón: empieza, pausa o continúa. */
    void alternarPomodoro() {
        if (pomodoro.fase() == Pomodoro.Fase.INACTIVO) {
            iniciarPomodoro(notaActiva);
        } else if (pomodoro.corriendo()) {
            pomodoro.pausar(Instant.now());
        } else {
            pomodoro.reanudar(Instant.now());
        }
        avisarCambio();
    }

    void saltar() {
        Pomodoro.Evento e = pomodoro.saltar(Instant.now());
        if (e != null) {
            cerrarFase(e, false);
        }
        avisarCambio();
    }

    void detener() {
        Pomodoro.Evento e = pomodoro.detener(Instant.now());
        if (e != null) {
            cerrarFase(e, false);
        }
        avisarCambio();
    }

    void ajustarPomodoro(Pomodoro.Ajustes ajustes) {
        pomodoro.ajustes(ajustes);
        avisarCambio();
    }

    private void tic() {
        Pomodoro.Evento e = pomodoro.tick(Instant.now());
        if (e != null) {
            cerrarFase(e, true);
        }
        registrar(medidor.revisar(LocalDateTime.now()));
        if (segundos % 60 == 3) {
            revisarEntregas();
        }
        segundos++;
        avisarCambio();
    }

    private void cerrarFase(Pomodoro.Evento e, boolean sonar) {
        if (e.terminada() == Pomodoro.Fase.FOCO && e.duracion().compareTo(Duration.ofMinutes(1)) >= 0) {
            LocalDateTime fin = LocalDateTime.now();
            almacen.agregar(new Sesion(fin.minus(e.duracion()), fin, proyectoDelFoco, notaActiva, Sesion.Tipo.FOCO));
            guardar();
        }
        if (e.siguiente() == Pomodoro.Fase.FOCO || e.siguiente() == Pomodoro.Fase.INACTIVO) {
            proyectoDelFoco = proyecto;
        }
        if (sonar && e.completa()) {
            if (almacen.config().sonido()) {
                Tono.campana(e.terminada() != Pomodoro.Fase.FOCO);
            }
            String texto = switch (e.siguiente()) {
                case PAUSA_LARGA -> "Foco terminado. Descanso largo de " + pomodoro.ajustes().largaMin() + " min.";
                case PAUSA_CORTA -> "Foco terminado. Descansa " + pomodoro.ajustes().cortaMin() + " min.";
                default -> "Fin de la pausa. A trabajar.";
            };
            notificaciones.agregar(texto, abrir);
        }
    }

    private void revisarEntregas() {
        for (Entregas.Aviso a : Entregas.avisos(almacen.notas(), LocalDateTime.now())) {
            notificaciones.agregarUnaVez(a.clave(), a.texto(), abrir);
        }
    }

    // ---------------------------------------------------------------- datos

    private void registrar(List<Sesion> sesiones) {
        if (!sesiones.isEmpty()) {
            sesiones.forEach(almacen::agregar);
            guardar();
        }
    }

    void guardar() {
        try {
            almacen.guardar();
        } catch (IOException e) {
            // No poder guardar no debe interrumpir el trabajo: se reintenta en el próximo cambio.
        }
    }

    /** Al salir: lo que estaba midiéndose queda registrado. */
    void cerrar() {
        reloj.stop();
        Pomodoro.Evento e = pomodoro.detener(Instant.now());
        if (e != null) {
            cerrarFase(e, false);
        }
        registrar(medidor.cerrar());
        guardar();
    }

    /** Tiempo trabajado hoy en el proyecto actual, contando lo que aún está abierto. */
    Duration hoy() {
        return enRango(LocalDateTime.now().toLocalDate().atStartOfDay(), LocalDateTime.now().plusSeconds(1));
    }

    Duration enRango(LocalDateTime desde, LocalDateTime hasta) {
        return Reportes.tiempo(conAbiertas(), proyecto, desde, hasta);
    }

    /** Todo lo trabajado, de cualquier proyecto, sin contar dos veces lo que coincide. */
    Duration totalGeneral() {
        return Reportes.tiempo(conAbiertas(), null, LocalDateTime.of(2000, 1, 1, 0, 0), LocalDateTime.now().plusDays(1));
    }

    Duration totalDelProyecto() {
        return Reportes.tiempo(conAbiertas(), proyecto, LocalDateTime.of(2000, 1, 1, 0, 0), LocalDateTime.now().plusDays(1));
    }

    /** Las sesiones guardadas más lo que está corriendo ahora (actividad y pomodoro). */
    List<Sesion> conAbiertas() {
        List<Sesion> todas = new ArrayList<>(almacen.sesiones());
        LocalDateTime ahora = LocalDateTime.now();
        if (medidor.activo(ahora) && !medidor.enCurso().isZero()) {
            todas.add(new Sesion(ahora.minus(medidor.enCurso()), ahora, proyecto, "", Sesion.Tipo.ACTIVO));
        }
        if (pomodoro.fase() == Pomodoro.Fase.FOCO) {
            Duration hecho = pomodoro.transcurrido(Instant.now());
            if (!hecho.isZero()) {
                todas.add(new Sesion(ahora.minus(hecho), ahora, proyectoDelFoco, notaActiva, Sesion.Tipo.FOCO));
            }
        }
        return todas;
    }

    /** La entrega pendiente más cercana (de cualquier proyecto), o null. */
    Nota proximaEntrega() {
        Nota mejor = null;
        for (Nota n : almacen.notas()) {
            if (!n.hecha() && n.entrega() != null && (mejor == null || n.entrega().isBefore(mejor.entrega()))) {
                mejor = n;
            }
        }
        return mejor;
    }

    long valorHoy() {
        return Finanzas.valor(hoy(), almacen.tarifaDe(proyecto));
    }

    private void avisarCambio() {
        for (Runnable r : List.copyOf(oyentes)) {
            r.run();
        }
    }
}
