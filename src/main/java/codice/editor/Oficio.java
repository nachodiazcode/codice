package codice.editor;

import java.util.List;

/** Un lenguaje o un framework con el que se puede empezar un archivo. */
public enum Oficio {
    JAVA("java", "Java de escritorio", "Una ventana para macOS, Windows y Linux.", Lenguaje.JAVA, "Principal"),
    PYTHON("python", "Python", "Un programa que se corre con python3.", Lenguaje.PYTHON, "principal"),
    JAVASCRIPT("javascript", "JavaScript", "Un archivo para el navegador o para Node.", Lenguaje.JAVASCRIPT, "principal"),
    TYPESCRIPT("typescript", "TypeScript", "JavaScript con tipos.", Lenguaje.TYPESCRIPT, "principal"),
    REACT("react", "React", "Un componente con estado.", Lenguaje.JSX, "Contador"),
    ANGULAR("angular", "Angular", "Un componente con su plantilla.", Lenguaje.TYPESCRIPT, "panel.component"),
    VUE("vue", "Vue", "Un componente de una sola pieza.", Lenguaje.VUE, "App"),
    SVELTE("svelte", "Svelte", "Un componente con su estilo.", Lenguaje.SVELTE, "App"),
    PHP("php", "PHP", "Una página en el servidor.", Lenguaje.PHP, "index"),
    WORDPRESS("wordpress", "WordPress", "La cabecera de un plugin.", Lenguaje.PHP, "plugin"),
    SASS("sass", "Sass", "Una hoja con anidación.", Lenguaje.SASS, "estilos"),
    TAILWIND("tailwind", "Tailwind", "Una página que usa las clases de Tailwind.", Lenguaje.HTML, "pagina");

    public final String id;
    public final String nombre;
    public final String detalle;
    public final Lenguaje lenguaje;
    public final String alias;

    Oficio(String id, String nombre, String detalle, Lenguaje lenguaje, String alias) {
        this.id = id;
        this.nombre = nombre;
        this.detalle = detalle;
        this.lenguaje = lenguaje;
        this.alias = alias;
    }

    public static Oficio porId(String id) {
        if (id == null) {
            return null;
        }
        for (Oficio oficio : values()) {
            if (oficio.id.equals(id)) {
                return oficio;
            }
        }
        return null;
    }

    public String plantilla() {
        return switch (this) {
            case JAVA -> """
                    import javax.swing.JFrame;
                    import javax.swing.JLabel;

                    public class Principal {
                        public static void main(String[] args) {
                            JFrame ventana = new JFrame("Principal");
                            ventana.add(new JLabel("Hola"));
                            ventana.setSize(640, 400);
                            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                            ventana.setVisible(true);
                        }
                    }
                    """;
            case PYTHON -> """
                    def main():
                        print("listo")


                    if __name__ == "__main__":
                        main()
                    """;
            case JAVASCRIPT -> """
                    function main() {
                      console.log("listo");
                    }

                    main();
                    """;
            case TYPESCRIPT -> """
                    function main(mensaje: string): string {
                      return mensaje;
                    }

                    console.log(main("listo"));
                    """;
            case REACT -> """
                    import { useState } from "react";

                    export function Contador() {
                      const [n, setN] = useState(0);
                      return <button onClick={() => setN(n + 1)}>{n}</button>;
                    }
                    """;
            case ANGULAR -> """
                    import { Component } from "@angular/core";

                    @Component({
                      selector: "app-panel",
                      template: "<p>{{ mensaje }}</p>",
                    })
                    export class PanelComponent {
                      mensaje = "listo";
                    }
                    """;
            case VUE -> """
                    <script setup>
                    import { ref } from "vue";
                    const n = ref(0);
                    </script>

                    <template>
                      <button @click="n++">{{ n }}</button>
                    </template>
                    """;
            case SVELTE -> """
                    <script>
                      let n = 0;
                    </script>

                    <button on:click={() => n++}>{n}</button>
                    """;
            case PHP -> """
                    <?php
                    function codice_saludo(string $nombre): string {
                        return '<p>' . htmlspecialchars($nombre, ENT_QUOTES, 'UTF-8') . '</p>';
                    }
                    """;
            case WORDPRESS -> """
                    <?php
                    /**
                     * Plugin Name: Códice
                     */
                    function codice_saludo($nombre) {
                        return '<p>' . esc_html($nombre) . '</p>';
                    }
                    """;
            case SASS -> """
                    $tinta: #e0b07a;

                    .saludo {
                      color: $tinta;
                      &:hover { color: #e7e3da; }
                    }
                    """;
            case TAILWIND -> """
                    <!DOCTYPE html>
                    <html lang="es">
                      <body class="bg-stone-950 text-stone-100">
                        <h1 class="text-amber-200">Listo</h1>
                      </body>
                    </html>
                    """;
        };
    }

    public List<String> palabras() {
        return switch (this) {
            case REACT -> List.of("useState", "useEffect", "useRef", "props", "className");
            case ANGULAR -> List.of("Component", "Injectable", "Input", "Output", "ngOnInit");
            case VUE -> List.of("ref", "computed", "watch", "defineProps");
            case SVELTE -> List.of("onMount", "createEventDispatcher");
            case WORDPRESS -> List.of("add_action", "add_filter", "esc_html", "wp_enqueue_script", "get_template_directory");
            case TAILWIND -> List.of("class", "flex", "grid", "bg-stone-950", "text-amber-200");
            case PHP -> List.of("htmlspecialchars", "echo", "array", "string");
            default -> List.of();
        };
    }
}
