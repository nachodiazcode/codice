package codice.desafios;

import java.util.List;

/** Un reto de programación: qué pide, cómo se llama la función en cada lenguaje y los casos que debe pasar. */
public record Desafio(String id, String titulo, Nivel nivel, String tema, String enunciado, String funcionPy,
                      String funcionJs, List<String> parametros, List<Caso> casos, String pista) {

    public enum Nivel {
        BASICO("Básico"), INTERMEDIO("Intermedio"), AVANZADO("Avanzado"), EXPERTO("Experto");

        public final String nombre;

        Nivel(String nombre) {
            this.nombre = nombre;
        }
    }

    /** Argumentos y resultado esperado, escritos en JSON. */
    public record Caso(String argumentos, String esperado) {
    }

    public Desafio {
        parametros = List.copyOf(parametros);
        casos = List.copyOf(casos);
    }

    public String inicio(Lenguaje lenguaje) {
        String params = String.join(", ", parametros);
        return switch (lenguaje) {
            case PYTHON -> "# " + titulo + "\n# " + enunciado.replace("\n", "\n# ") + "\n\n"
                    + "def " + funcionPy + "(" + params + "):\n    # Tu código aquí\n    pass\n";
            case JAVASCRIPT -> "// " + titulo + "\n// " + enunciado.replace("\n", "\n// ") + "\n\n"
                    + "function " + funcionJs + "(" + params + ") {\n  // Tu código aquí\n}\n";
        };
    }

    public enum Lenguaje {
        PYTHON("Python", ".py"), JAVASCRIPT("JavaScript", ".js");

        public final String nombre;
        public final String extension;

        Lenguaje(String nombre, String extension) {
            this.nombre = nombre;
            this.extension = extension;
        }
    }
}
