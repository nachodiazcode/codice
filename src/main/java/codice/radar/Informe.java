package codice.radar;

import codice.radar.Radar.Funcion;
import codice.radar.Radar.Hallazgo;
import codice.radar.Regla.Gravedad;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** El resultado de analizar un proyecto: los hallazgos, los números y un puntaje orientativo. */
public record Informe(Path raiz, List<Hallazgo> hallazgos, int archivos, long lineas, long milisegundos,
                      List<Funcion> peoresFunciones, int funciones) {

    public int cuenta(Gravedad gravedad) {
        int n = 0;
        for (Hallazgo h : hallazgos) {
            if (h.gravedad() == gravedad) {
                n++;
            }
        }
        return n;
    }

    public Map<Regla, Integer> porRegla() {
        Map<Regla, Integer> cuenta = new EnumMap<>(Regla.class);
        for (Hallazgo h : hallazgos) {
            cuenta.merge(h.regla(), 1, Integer::sum);
        }
        return cuenta;
    }

    /**
     * De 0 a 100. Resta según la gravedad de lo hallado, repartido por cada mil líneas: un proyecto grande
     * no sale peor solo por ser grande. Es una brújula, no una nota.
     */
    public int puntaje() {
        double penalizacion = cuenta(Gravedad.ALERTA) * 10.0 + cuenta(Gravedad.AVISO) * 3.0
                + cuenta(Gravedad.INFO) * 0.5;
        double kloc = Math.max(1.0, lineas / 1000.0);
        return (int) Math.max(0, Math.min(100, Math.round(100 - 2 * penalizacion / kloc)));
    }

    public String veredicto() {
        int p = puntaje();
        if (p >= 90) {
            return "Muy sano";
        }
        if (p >= 75) {
            return "Sano";
        }
        if (p >= 55) {
            return "Mejorable";
        }
        return "Necesita cariño";
    }

    public String relativa(Path ruta) {
        if (ruta == null) {
            return "";
        }
        if (raiz != null && ruta.startsWith(raiz)) {
            return raiz.relativize(ruta).toString().replace('\\', '/');
        }
        return ruta.toString();
    }

    /** Informe en Markdown para compartir o guardar en el repositorio. */
    public String aMarkdown(boolean conExplicaciones) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Radar de calidad\n\n");
        sb.append("Proyecto: `").append(raiz == null ? "" : raiz.getFileName()).append("` · ")
                .append(LocalDate.now()).append("\n\n");
        sb.append("**Puntaje orientativo: ").append(puntaje()).append("/100 · ").append(veredicto()).append("**  \n");
        sb.append(archivos).append(" archivos · ").append(lineas).append(" líneas · ").append(funciones)
                .append(" funciones · analizado en ").append(milisegundos).append(" ms\n\n");
        sb.append("| Gravedad | Hallazgos |\n| --- | ---: |\n");
        for (Gravedad g : new Gravedad[] {Gravedad.ALERTA, Gravedad.AVISO, Gravedad.INFO}) {
            sb.append("| ").append(g.etiqueta).append(" | ").append(cuenta(g)).append(" |\n");
        }
        if (!peoresFunciones.isEmpty()) {
            sb.append("\n## Funciones que más cuestan\n\n| Función | Archivo | Líneas | Ramas | Niveles |\n| --- | --- | ---: | ---: | ---: |\n");
            for (Funcion f : peoresFunciones.subList(0, Math.min(10, peoresFunciones.size()))) {
                sb.append("| `").append(f.nombre()).append("` | ").append(relativa(f.ruta())).append(':').append(f.linea())
                        .append(" | ").append(f.longitud()).append(" | ").append(f.complejidad()).append(" | ")
                        .append(f.anidacion()).append(" |\n");
            }
        }
        Map<Regla, Integer> cuenta = porRegla();
        List<Regla> reglas = new ArrayList<>(cuenta.keySet());
        reglas.sort(Comparator.comparing((Regla r) -> r.gravedadBase).reversed().thenComparing(Enum::ordinal));
        for (Regla regla : reglas) {
            sb.append("\n## ").append(regla.titulo).append(" (").append(cuenta.get(regla)).append(")\n\n");
            if (conExplicaciones) {
                sb.append("> **Por qué importa:** ").append(regla.porQue).append("  \n> **Cómo arreglarlo:** ")
                        .append(regla.comoArreglar).append("\n\n");
            }
            int mostrados = 0;
            for (Hallazgo h : hallazgos) {
                if (h.regla() == regla) {
                    if (mostrados++ >= 40) {
                        sb.append("- … y ").append(cuenta.get(regla) - 40).append(" más\n");
                        break;
                    }
                    sb.append("- `").append(relativa(h.ruta())).append(':').append(h.linea()).append("` — ")
                            .append(h.detalle()).append('\n');
                }
            }
        }
        if (hallazgos.isEmpty()) {
            sb.append("\nSin hallazgos. Buen trabajo.\n");
        }
        return sb.toString();
    }
}
