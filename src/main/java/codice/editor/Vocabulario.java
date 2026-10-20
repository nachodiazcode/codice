package codice.editor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Palabras del lenguaje, del framework y del propio archivo. */
public final class Vocabulario {
    public record Opcion(String titulo, String detalle, String insercion) {
    }

    private Vocabulario() {
    }

    public static List<Opcion> buscar(Lenguaje lenguaje, Oficio oficio, String prefijo, String alrededor) {
        if (prefijo == null || prefijo.length() < 2) {
            return List.of();
        }
        List<Opcion> contextuales = Contextual.sugerir(lenguaje, prefijo, alrededor);
        if (contextuales != null) {
            return List.copyOf(contextuales);
        }
        String bajo = prefijo.toLowerCase(Locale.ROOT);
        Set<String> vistos = new LinkedHashSet<>();
        List<Opcion> salida = new ArrayList<>();
        for (String palabra : palabras(lenguaje)) {
            sumar(salida, vistos, bajo, palabra, lenguaje.nombre);
        }
        if (oficio != null) {
            for (String palabra : oficio.palabras()) {
                sumar(salida, vistos, bajo, palabra, oficio.nombre);
            }
        }
        if (alrededor != null) {
            String actual = "";
            for (int i = 0; i < alrededor.length() && salida.size() < 8; i++) {
                char c = alrededor.charAt(i);
                if (esLetra(c)) {
                    actual += c;
                } else {
                    if (actual.length() >= 3 && !actual.equals(prefijo)) {
                        sumar(salida, vistos, bajo, actual, "en el archivo");
                    }
                    actual = "";
                }
            }
        }
        if (salida.size() > 8) {
            return List.copyOf(salida.subList(0, 8));
        }
        return List.copyOf(salida);
    }

    private static void sumar(List<Opcion> salida, Set<String> vistos, String prefijo, String palabra, String detalle) {
        if (salida.size() >= 8 || palabra.length() < 2) {
            return;
        }
        if (!palabra.toLowerCase(Locale.ROOT).startsWith(prefijo) || palabra.equalsIgnoreCase(prefijo)) {
            return;
        }
        if (vistos.add(palabra)) {
            salida.add(new Opcion(palabra, detalle, palabra));
        }
    }

    private static boolean esLetra(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '$';
    }

    private static List<String> palabras(Lenguaje lenguaje) {
        if (lenguaje == null) {
            return List.of();
        }
        return switch (lenguaje) {
            case JAVA -> List.of("abstract", "boolean", "class", "else", "extends", "final", "for", "if", "implements",
                    "import", "int", "interface", "new", "package", "private", "protected", "public", "return",
                    "static", "String", "super", "this", "try", "catch", "void", "while");
            case JAVASCRIPT, JSX -> List.of("async", "await", "class", "const", "console", "document", "else", "export",
                    "false", "for", "from", "function", "if", "import", "let", "new", "null", "return", "this", "true",
                    "undefined", "while");
            case TYPESCRIPT, TSX -> List.of("async", "await", "class", "const", "else", "export", "extends", "for",
                    "from", "function", "if", "implements", "import", "interface", "let", "number", "return", "string",
                    "this", "type", "void", "while");
            case PYTHON -> List.of("and", "as", "async", "await", "class", "def", "elif", "else", "except", "False",
                    "for", "from", "if", "import", "in", "lambda", "None", "not", "or", "print", "return", "self",
                    "True", "try", "while", "with");
            case PHP -> List.of("array", "class", "echo", "else", "elseif", "foreach", "function", "if", "include",
                    "namespace", "private", "protected", "public", "require", "return", "string", "use", "while");
            case CSS, SASS, LESS -> List.of("background", "border", "color", "content", "display", "flex", "font-size",
                    "grid", "height", "margin", "padding", "position", "width");
            case HTML, VUE, SVELTE -> List.of("button", "class", "div", "footer", "form", "header", "href", "input",
                    "main", "section", "span", "src");
            default -> List.of();
        };
    }
}
