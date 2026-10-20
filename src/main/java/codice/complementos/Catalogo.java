package codice.complementos;

import java.util.List;

/** Complementos que vienen con Códice y se copian al instalarlos. */
public final class Catalogo {
    public record Incluido(String id, String nombre, String descripcion, List<String> archivos) {
    }

    public static final List<Incluido> INCLUIDOS = List.of(
            new Incluido("github", "GitHub",
                    "Descarga un repositorio público de GitHub o GitLab y lo abre.",
                    List.of("codice.properties")),
            new Incluido("radar", "Radar de calidad",
                    "Revisa el proyecto: secretos, pendientes, errores tragados y funciones enormes. Aprendiz explica; Experto mide.",
                    List.of("codice.properties")),
            new Incluido("react", "Plantillas React",
                    "Un componente y el arranque de una aplicación React.",
                    List.of("codice.properties", "Componente.jsx", "main.jsx")),
            new Incluido("vue", "Plantillas Vue",
                    "Un componente de una sola pieza para Vue.",
                    List.of("codice.properties", "App.vue")),
            new Incluido("angular", "Plantillas Angular",
                    "Un componente Angular con su plantilla HTML.",
                    List.of("codice.properties", "panel.component.ts", "panel.component.html")),
            new Incluido("svelte", "Plantillas Svelte",
                    "Un componente Svelte con su estilo.",
                    List.of("codice.properties", "App.svelte")),
            new Incluido("wordpress", "Plantillas WordPress",
                    "La cabecera de un plugin para WordPress.",
                    List.of("codice.properties", "plugin.php")),
            new Incluido("tailwind", "Plantillas Tailwind",
                    "La hoja de Tailwind y una página con sus clases.",
                    List.of("codice.properties", "estilos.css", "pagina.html")),
            new Incluido("sass", "Plantillas Sass",
                    "Una hoja Sass con anidación.",
                    List.of("codice.properties", "estilos.scss")));

    private Catalogo() {
    }

    public static Incluido porId(String id) {
        for (Incluido incluido : INCLUIDOS) {
            if (incluido.id().equals(id)) {
                return incluido;
            }
        }
        return null;
    }
}
