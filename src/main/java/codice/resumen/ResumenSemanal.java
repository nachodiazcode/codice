package codice.resumen;

import codice.git.Git;
import codice.tiempo.Almacen;
import codice.tiempo.Finanzas;
import codice.tiempo.Nota;
import codice.tiempo.Reportes;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * El resumen de la semana como lo pediría un scrum master: qué se entregó (commits por tipo), cuánto
 * tiempo costó y cuánto vale, qué entregas se cumplieron y qué viene. Texto plano, listo para un correo.
 */
public final class ResumenSemanal {
    private ResumenSemanal() {
    }

    /** Asunto y cuerpo del correo. */
    public record Texto(String asunto, String cuerpo) {
    }

    private static final Locale ES = new Locale("es");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE d", ES);
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d 'de' MMMM", ES);
    private static final Pattern CONVENCIONAL = Pattern.compile("^(\\w+)(?:\\(([^)]*)\\))?!?:\\s*(.+)$");
    private static final List<String> ORDEN = List.of("feat", "fix", "perf", "refactor", "test", "docs", "style",
            "build", "ci", "chore", "otros");
    private static final Map<String, String> NOMBRES = Map.ofEntries(
            Map.entry("feat", "Funciones nuevas"), Map.entry("fix", "Arreglos"), Map.entry("perf", "Rendimiento"),
            Map.entry("refactor", "Refactor"), Map.entry("test", "Pruebas"), Map.entry("docs", "Documentación"),
            Map.entry("style", "Estilo"), Map.entry("build", "Compilación"), Map.entry("ci", "Integración continua"),
            Map.entry("chore", "Mantenimiento"), Map.entry("otros", "Otros cambios"));
    private static final int MAX_POR_TIPO = 8;

    /**
     * @param lunes    el lunes de la semana a resumir
     * @param almacen  horas, tarifas y notas de Tiempo
     * @param commits  commits de la semana por nombre de proyecto
     * @param ahora    para saber qué entregas quedan por delante
     */
    public static Texto armar(LocalDate lunes, Almacen almacen, Map<String, List<Git.Registro>> commits,
                              LocalDateTime ahora) {
        LocalDate domingo = lunes.plusDays(6);
        String rango = lunes.getMonth() == domingo.getMonth()
                ? lunes.getDayOfMonth() + " al " + domingo.format(DIA_MES)
                : lunes.format(DIA_MES) + " al " + domingo.format(DIA_MES);
        String asunto = "Códice · Resumen semanal del " + rango;
        StringBuilder b = new StringBuilder();
        b.append("Resumen de la semana: lunes ").append(rango).append(".\n");

        // ---- tiempo
        Map<String, Duration> porProyecto = Reportes.porProyecto(almacen.sesiones(), lunes, domingo);
        Duration total = Duration.ZERO;
        long valor = 0;
        for (Map.Entry<String, Duration> e : porProyecto.entrySet()) {
            total = total.plus(e.getValue());
            valor += Finanzas.valor(e.getValue(), almacen.tarifaDe(e.getKey()));
        }
        b.append("\nTIEMPO\n");
        if (total.isZero()) {
            b.append("  Sin horas registradas esta semana.\n");
        } else {
            b.append("  ").append(Finanzas.horas(total)).append(" en ").append(porProyecto.size())
                    .append(porProyecto.size() == 1 ? " proyecto" : " proyectos");
            if (valor > 0) {
                b.append(" · valor estimado ").append(Finanzas.dinero(valor, almacen.config().moneda()))
                        .append(' ').append(almacen.config().moneda().codigo());
            }
            b.append('\n');
            for (Map.Entry<String, Duration> e : porProyecto.entrySet()) {
                b.append("  · ").append(almacen.proyecto(e.getKey()).nombre()).append(" — ")
                        .append(Finanzas.horas(e.getValue())).append('\n');
            }
            Map<LocalDate, Duration> dias = Reportes.porDia(almacen.sesiones(), null, lunes, domingo);
            LocalDate mejor = null;
            for (Map.Entry<LocalDate, Duration> e : dias.entrySet()) {
                if (mejor == null || e.getValue().compareTo(dias.get(mejor)) > 0) {
                    mejor = e.getKey();
                }
            }
            if (mejor != null && !dias.get(mejor).isZero()) {
                b.append("  Día más productivo: ").append(mejor.format(DIA)).append(" (")
                        .append(Finanzas.horas(dias.get(mejor))).append(")\n");
            }
        }

        // ---- commits
        int cuantos = commits.values().stream().mapToInt(List::size).sum();
        Map<String, List<String>> porTipo = new LinkedHashMap<>();
        for (String t : ORDEN) {
            porTipo.put(t, new ArrayList<>());
        }
        boolean variosProyectos = commits.values().stream().filter(l -> !l.isEmpty()).count() > 1;
        for (Map.Entry<String, List<Git.Registro>> e : commits.entrySet()) {
            for (Git.Registro r : e.getValue()) {
                Matcher m = CONVENCIONAL.matcher(r.asunto());
                String tipo = m.matches() ? m.group(1).toLowerCase(Locale.ROOT) : "otros";
                if (!porTipo.containsKey(tipo)) {
                    tipo = "otros";
                }
                String texto = m.matches() ? (m.group(2) == null || m.group(2).isBlank() ? "" : m.group(2) + ": ")
                        + m.group(3) : r.asunto();
                porTipo.get(tipo).add(texto + "  (" + (variosProyectos ? e.getKey() + " · " : "")
                        + r.fecha().format(DIA) + ", " + r.hash() + ")");
            }
        }
        b.append("\nCOMMITS (").append(cuantos).append(")\n");
        if (cuantos == 0) {
            b.append("  Sin commits esta semana.\n");
        } else {
            List<String> conteo = new ArrayList<>();
            for (Map.Entry<String, List<String>> e : porTipo.entrySet()) {
                if (!e.getValue().isEmpty()) {
                    conteo.add(e.getKey() + " " + e.getValue().size());
                }
            }
            b.append("  ").append(String.join(" · ", conteo)).append('\n');
            for (Map.Entry<String, List<String>> e : porTipo.entrySet()) {
                List<String> lista = e.getValue();
                if (lista.isEmpty()) {
                    continue;
                }
                b.append("\n  ").append(NOMBRES.get(e.getKey())).append('\n');
                for (int i = 0; i < Math.min(MAX_POR_TIPO, lista.size()); i++) {
                    b.append("  · ").append(lista.get(i)).append('\n');
                }
                if (lista.size() > MAX_POR_TIPO) {
                    b.append("  · …y ").append(lista.size() - MAX_POR_TIPO).append(" más\n");
                }
            }
        }

        // ---- entregas
        List<Nota> cumplidas = new ArrayList<>();
        List<Nota> atrasadas = new ArrayList<>();
        List<Nota> proximas = new ArrayList<>();
        LocalDateTime inicio = lunes.atStartOfDay();
        LocalDateTime fin = domingo.plusDays(1).atStartOfDay();
        for (Nota n : almacen.notas()) {
            if (n.entrega() == null) {
                continue;
            }
            boolean enSemana = !n.entrega().isBefore(inicio) && n.entrega().isBefore(fin);
            if (n.hecha() && enSemana) {
                cumplidas.add(n);
            } else if (!n.hecha() && n.entrega().isBefore(ahora)) {
                atrasadas.add(n);
            } else if (!n.hecha() && n.entrega().isBefore(ahora.plusDays(7))) {
                proximas.add(n);
            }
        }
        proximas.sort((x, y) -> x.entrega().compareTo(y.entrega()));
        b.append("\nENTREGAS\n");
        if (cumplidas.isEmpty() && atrasadas.isEmpty() && proximas.isEmpty()) {
            b.append("  Sin entregas con fecha.\n");
        }
        for (Nota n : cumplidas) {
            b.append("  ✓ ").append(n.titulo()).append(" (").append(n.entrega().format(DIA)).append(")\n");
        }
        for (Nota n : atrasadas) {
            b.append("  ✗ ").append(n.titulo()).append(" — atrasada desde ").append(n.entrega().format(DIA))
                    .append('\n');
        }
        for (Nota n : proximas) {
            b.append("  → ").append(n.titulo()).append(" — vence ").append(n.entrega().format(DIA)).append('\n');
        }

        // ---- retrospectiva
        List<String> ideas = retro(porTipo, total, cumplidas.size(), atrasadas.size(), cuantos);
        if (!ideas.isEmpty()) {
            b.append("\nPARA LA PRÓXIMA SEMANA\n");
            for (String idea : ideas) {
                b.append("  · ").append(idea).append('\n');
            }
        }
        b.append("\n— Enviado desde Códice. Todo se calculó en tu equipo; nada salió de él sin ti.\n");
        return new Texto(asunto, b.toString());
    }

    private static List<String> retro(Map<String, List<String>> porTipo, Duration total, int cumplidas,
                                      int atrasadas, int commits) {
        List<String> ideas = new ArrayList<>();
        int feat = porTipo.get("feat").size();
        int fix = porTipo.get("fix").size();
        int test = porTipo.get("test").size();
        int otros = porTipo.get("otros").size();
        if (fix > feat && fix >= 3) {
            ideas.add("Hubo más arreglos (" + fix + ") que funciones (" + feat
                    + "): una ronda de pruebas puede ahorrar los próximos.");
        }
        if (feat >= 3 && test == 0) {
            ideas.add(feat + " funciones nuevas sin commits de pruebas: reserva un rato para testearlas.");
        }
        if (commits >= 4 && otros * 2 > commits) {
            ideas.add("La mitad de los commits no sigue Conventional Commits: prueba «✦ Sugerir» en el panel de GitHub.");
        }
        if (atrasadas > 0) {
            ideas.add(atrasadas + (atrasadas == 1 ? " entrega atrasada" : " entregas atrasadas")
                    + ": renegocia la fecha o divídela en tareas más chicas.");
        }
        if (total.toHours() >= 45) {
            ideas.add("Más de 45 horas: cuida el ritmo sostenible, el sprint también es una maratón.");
        }
        if (commits > 0 && total.toMinutes() > 0 && cumplidas > 0 && ideas.isEmpty()) {
            ideas.add("Buena semana: mantén este ritmo y celebra lo entregado.");
        }
        return ideas;
    }
}
