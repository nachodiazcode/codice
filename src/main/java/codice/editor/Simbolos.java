package codice.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Encuentra clases, funciones, secciones y similares con expresiones regulares, línea por línea.
 * No entiende el código como un compilador: prefiere ser rápido y estar casi siempre en lo cierto.
 */
public final class Simbolos {
    public record Simbolo(String nombre, String tipo, int linea, int nivel) {
    }

    /** Por encima de este tamaño no se analiza: el panel tardaría más de lo que ayuda. */
    public static final int MAXIMO_CARACTERES = 4_000_000;
    public static final int MAXIMO_SIMBOLOS = 5000;

    private static final Set<String> PALABRAS = Set.of(
            "if", "for", "while", "switch", "catch", "return", "new", "else", "try", "throw", "do", "case",
            "synchronized", "assert", "super", "this", "function", "await", "typeof", "delete", "in", "of", "with");

    private static final String MODIFICADORES_JAVA =
            "(?:(?:public|protected|private|abstract|static|final|sealed|non-sealed|strictfp|default|synchronized|native)\\s+)*";

    private static final Pattern JAVA_TIPO = Pattern.compile(
            "^\\s*" + MODIFICADORES_JAVA + "(class|interface|enum|record|@interface)\\s+(\\w+)");
    private static final Pattern JAVA_METODO = Pattern.compile(
            "^\\s+" + MODIFICADORES_JAVA + "(?:<[^>]+>\\s+)?([\\w.<>\\[\\],?]+(?:\\s*<[^>]*>)?)\\s+(\\w+)\\s*\\([^;=]*$");
    private static final Pattern JAVA_CONSTRUCTOR = Pattern.compile(
            "^\\s+(?:public|protected|private)\\s+([A-Z]\\w*)\\s*\\([^;=]*$");

    private static final Pattern JS_FUNCION = Pattern.compile(
            "^\\s*(?:export\\s+)?(?:default\\s+)?(?:async\\s+)?function\\s*\\*?\\s*(\\w+)");
    private static final Pattern JS_CLASE = Pattern.compile(
            "^\\s*(?:export\\s+)?(?:default\\s+)?(?:abstract\\s+)?(class|interface|enum)\\s+(\\w+)");
    private static final Pattern JS_TIPO = Pattern.compile("^\\s*(?:export\\s+)?(?:declare\\s+)?type\\s+(\\w+)\\s*(?:<[^=]*>)?\\s*=");
    private static final Pattern JS_FLECHA = Pattern.compile(
            "^\\s*(?:export\\s+)?(?:const|let|var)\\s+(\\w+)\\s*(?::[^=]+)?=\\s*(?:async\\s*)?(?:function\\b|\\([^)]*\\)\\s*(?::[^=]+)?=>|\\w+\\s*=>)");
    private static final Pattern JS_METODO = Pattern.compile(
            "^\\s+(?:(?:static|async|get|set|public|private|protected|readonly)\\s+)*(\\w+)\\s*(?:<[^>]*>)?\\([^;]*\\)\\s*(?::\\s*[^{;=]+)?\\{.*$");

    private static final Pattern PY = Pattern.compile("^(\\s*)(?:async\\s+)?(def|class)\\s+(\\w+)");

    private static final Pattern PHP_TIPO = Pattern.compile(
            "^\\s*(?:(?:abstract|final|readonly)\\s+)*(class|interface|trait|enum)\\s+(\\w+)");
    private static final Pattern PHP_FUNCION = Pattern.compile(
            "^\\s*(?:(?:public|protected|private|static|final|abstract)\\s+)*function\\s+&?(\\w+)");

    private static final Pattern CSS = Pattern.compile("^([^\\s@/}*][^{};]*?|@(?:media|keyframes|font-face|supports)[^{};]*?)\\s*\\{\\s*$");

    private static final Pattern MD = Pattern.compile("^(#{1,6})\\s+(.+?)\\s*#*\\s*$");

    private static final Pattern SQL = Pattern.compile(
            "^\\s*create\\s+(?:or\\s+replace\\s+)?(?:unique\\s+)?(table|view|function|procedure|index|trigger)\\s+(?:if\\s+not\\s+exists\\s+)?([\\w.\"`]+)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern SHELL = Pattern.compile("^\\s*(?:function\\s+)?([\\w-]+)\\s*\\(\\)\\s*\\{?");

    private static final Pattern YAML = Pattern.compile("^([\\w.-]+):(?:\\s|$)");

    private static final Pattern HTML_ID = Pattern.compile("<(\\w+)[^>]*\\sid=[\"']([^\"']+)[\"']");
    private static final Pattern HTML_TITULO = Pattern.compile("<h([1-6])\\b[^>]*>\\s*([^<]+?)\\s*</h\\1>", Pattern.CASE_INSENSITIVE);
    private static final Pattern VUE_BLOQUE = Pattern.compile("^<(template|script|style)\\b");

    private Simbolos() {
    }

    public static List<Simbolo> extraer(CharSequence texto, Lenguaje lenguaje) {
        if (texto == null || lenguaje == null || texto.length() > MAXIMO_CARACTERES) {
            return List.of();
        }
        List<Simbolo> salida = new ArrayList<>();
        int linea = 0;
        int inicio = 0;
        int largo = texto.length();
        boolean bloqueCodigo = false;
        while (inicio <= largo && salida.size() < MAXIMO_SIMBOLOS) {
            int fin = inicio;
            while (fin < largo && texto.charAt(fin) != '\n') {
                fin++;
            }
            if (fin - inicio <= 400) {
                String texto1 = texto.subSequence(inicio, fin).toString();
                if (lenguaje == Lenguaje.MARKDOWN && texto1.startsWith("```")) {
                    bloqueCodigo = !bloqueCodigo;
                }
                if (!bloqueCodigo || lenguaje != Lenguaje.MARKDOWN) {
                    analizar(texto1, linea, lenguaje, salida);
                }
            }
            if (fin >= largo) {
                break;
            }
            inicio = fin + 1;
            linea++;
        }
        return List.copyOf(salida);
    }

    /** Símbolos con ese nombre exacto. */
    public static List<Simbolo> buscar(List<Simbolo> simbolos, String nombre) {
        List<Simbolo> salida = new ArrayList<>();
        for (Simbolo s : simbolos) {
            if (s.nombre().equals(nombre) && !s.tipo().equals("sección") && !s.tipo().equals("selector")) {
                salida.add(s);
            }
        }
        return salida;
    }

    private static void analizar(String l, int linea, Lenguaje lenguaje, List<Simbolo> salida) {
        if (l.isBlank()) {
            return;
        }
        switch (lenguaje) {
            case JAVA -> java(l, linea, salida);
            case JAVASCRIPT, JSX, TYPESCRIPT, TSX -> js(l, linea, salida);
            case PYTHON -> python(l, linea, salida);
            case PHP -> php(l, linea, salida);
            case CSS, SASS, LESS -> css(l, linea, salida);
            case MARKDOWN -> markdown(l, linea, salida);
            case SQL -> sql(l, linea, salida);
            case SHELL -> shell(l, linea, salida);
            case YAML -> yaml(l, linea, salida);
            case HTML, VUE, SVELTE -> html(l, linea, lenguaje, salida);
            default -> {
            }
        }
    }

    private static int nivelPorSangria(String l) {
        int espacios = 0;
        for (int i = 0; i < l.length(); i++) {
            char c = l.charAt(i);
            if (c == ' ') {
                espacios++;
            } else if (c == '\t') {
                espacios += 4;
            } else {
                break;
            }
        }
        return espacios / 4;
    }

    private static void java(String l, int linea, List<Simbolo> salida) {
        if (esComentario(l)) {
            return;
        }
        Matcher m = JAVA_TIPO.matcher(l);
        if (m.find()) {
            String tipo = switch (m.group(1)) {
                case "interface", "@interface" -> "interfaz";
                case "enum" -> "enumeración";
                case "record" -> "registro";
                default -> "clase";
            };
            salida.add(new Simbolo(m.group(2), tipo, linea, nivelPorSangria(l)));
            return;
        }
        m = JAVA_CONSTRUCTOR.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "constructor", linea, nivelPorSangria(l)));
            return;
        }
        m = JAVA_METODO.matcher(l);
        if (m.find() && !PALABRAS.contains(m.group(2)) && !PALABRAS.contains(m.group(1))) {
            salida.add(new Simbolo(m.group(2), "método", linea, nivelPorSangria(l)));
        }
    }

    private static void js(String l, int linea, List<Simbolo> salida) {
        if (esComentario(l)) {
            return;
        }
        Matcher m = JS_FUNCION.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "función", linea, nivelPorSangria(l)));
            return;
        }
        m = JS_CLASE.matcher(l);
        if (m.find()) {
            String tipo = m.group(1).equals("interface") ? "interfaz" : m.group(1).equals("enum") ? "enumeración" : "clase";
            salida.add(new Simbolo(m.group(2), tipo, linea, nivelPorSangria(l)));
            return;
        }
        m = JS_TIPO.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "tipo", linea, nivelPorSangria(l)));
            return;
        }
        m = JS_FLECHA.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "función", linea, nivelPorSangria(l)));
            return;
        }
        m = JS_METODO.matcher(l);
        if (m.find() && !PALABRAS.contains(m.group(1))) {
            salida.add(new Simbolo(m.group(1), "método", linea, nivelPorSangria(l)));
        }
    }

    private static void python(String l, int linea, List<Simbolo> salida) {
        Matcher m = PY.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(3), m.group(2).equals("class") ? "clase" : "función", linea,
                    nivelPorSangria(m.group(1))));
        }
    }

    private static void php(String l, int linea, List<Simbolo> salida) {
        if (esComentario(l)) {
            return;
        }
        Matcher m = PHP_TIPO.matcher(l);
        if (m.find()) {
            String tipo = m.group(1).equals("interface") ? "interfaz" : m.group(1).equals("enum") ? "enumeración"
                    : m.group(1).equals("trait") ? "trait" : "clase";
            salida.add(new Simbolo(m.group(2), tipo, linea, nivelPorSangria(l)));
            return;
        }
        m = PHP_FUNCION.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "función", linea, nivelPorSangria(l)));
        }
    }

    private static void css(String l, int linea, List<Simbolo> salida) {
        if (l.startsWith(" ") || l.startsWith("\t")) {
            return;
        }
        Matcher m = CSS.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1).trim(), "selector", linea, 0));
        }
    }

    private static void markdown(String l, int linea, List<Simbolo> salida) {
        Matcher m = MD.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(2), "sección", linea, m.group(1).length() - 1));
        }
    }

    private static void sql(String l, int linea, List<Simbolo> salida) {
        Matcher m = SQL.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(2).replace("\"", "").replace("`", ""), m.group(1).toLowerCase(java.util.Locale.ROOT),
                    linea, 0));
        }
    }

    private static void shell(String l, int linea, List<Simbolo> salida) {
        Matcher m = SHELL.matcher(l);
        if (m.find() && !PALABRAS.contains(m.group(1))) {
            salida.add(new Simbolo(m.group(1), "función", linea, 0));
        }
    }

    private static void yaml(String l, int linea, List<Simbolo> salida) {
        Matcher m = YAML.matcher(l);
        if (m.find()) {
            salida.add(new Simbolo(m.group(1), "clave", linea, 0));
        }
    }

    private static void html(String l, int linea, Lenguaje lenguaje, List<Simbolo> salida) {
        if (lenguaje != Lenguaje.HTML) {
            Matcher bloque = VUE_BLOQUE.matcher(l);
            if (bloque.find()) {
                salida.add(new Simbolo("<" + bloque.group(1) + ">", "sección", linea, 0));
                return;
            }
        }
        Matcher titulo = HTML_TITULO.matcher(l);
        if (titulo.find()) {
            salida.add(new Simbolo(titulo.group(2), "sección", linea, Integer.parseInt(titulo.group(1)) - 1));
            return;
        }
        Matcher id = HTML_ID.matcher(l);
        if (id.find()) {
            salida.add(new Simbolo("#" + id.group(2), id.group(1), linea, 1));
        }
    }

    private static boolean esComentario(String l) {
        String t = l.stripLeading();
        return t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("#");
    }
}
