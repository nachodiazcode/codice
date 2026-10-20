package codice.ui;

import codice.Ajustes;
import codice.git.Git;
import codice.resumen.ResumenSemanal;
import codice.tiempo.Reportes;
import codice.tiempo.Sesion;
import java.awt.Frame;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.Timer;

/**
 * El resumen semanal: junta horas y notas de Tiempo con los commits de cada proyecto trabajado, y los
 * viernes desde las 17:00 (o el fin de semana) avisa una vez que el borrador está listo.
 */
final class ServicioResumen {
    private final Frame padre;
    private final Ajustes ajustes;
    private final ServicioTiempo tiempo;
    private final Notificaciones notificaciones;
    private final Supplier<Path> carpeta;

    ServicioResumen(Frame padre, Ajustes ajustes, ServicioTiempo tiempo, Notificaciones notificaciones,
                    Supplier<Path> carpeta) {
        this.padre = padre;
        this.ajustes = ajustes;
        this.tiempo = tiempo;
        this.notificaciones = notificaciones;
        this.carpeta = carpeta;
    }

    /** Revisa cada 10 minutos si toca avisar. */
    void iniciar() {
        Timer aviso = new Timer(10 * 60_000, e -> revisar());
        aviso.setInitialDelay(60_000);
        aviso.start();
    }

    void mostrar() {
        VentanaResumen.mostrar(padre, ajustes, this::armar, false);
    }

    ResumenSemanal.Texto armar(LocalDate lunes) {
        LocalDateTime desde = lunes.atStartOfDay();
        LocalDateTime hasta = lunes.plusDays(7).atStartOfDay();
        Set<Path> carpetas = new LinkedHashSet<>();
        Path abierta = carpeta.get();
        if (abierta != null) {
            carpetas.add(abierta.toAbsolutePath().normalize());
        }
        for (Sesion s : tiempo.conAbiertas()) {
            if (!s.proyecto().isBlank() && s.fin().isAfter(desde) && s.inicio().isBefore(hasta)) {
                carpetas.add(Path.of(s.proyecto()));
            }
        }
        Map<String, List<Git.Registro>> commits = new LinkedHashMap<>();
        for (Path c : carpetas) {
            if (!Files.isDirectory(c)) {
                continue;
            }
            List<Git.Registro> lista = new Git(c).registro(desde, hasta);
            if (!lista.isEmpty()) {
                commits.put(c.getFileName() == null ? c.toString() : c.getFileName().toString(), lista);
            }
        }
        return ResumenSemanal.armar(lunes, tiempo.almacen(), commits, LocalDateTime.now());
    }

    void revisar() {
        if (!ajustes.resumenSemanal() || ajustes.suspendido()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        String lunes = Reportes.lunes(ahora.toLocalDate()).toString();
        if (toca(ahora) && !lunes.equals(ajustes.resumenUltimo())) {
            ajustes.resumenUltimo(lunes);
            notificaciones.agregar("Tu resumen semanal está listo para enviarlo por correo ✉", this::mostrar);
        }
    }

    /** Viernes desde las 17:00, sábado o domingo. */
    static boolean toca(LocalDateTime ahora) {
        DayOfWeek dia = ahora.getDayOfWeek();
        return dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY
                || dia == DayOfWeek.FRIDAY && ahora.getHour() >= 17;
    }
}
