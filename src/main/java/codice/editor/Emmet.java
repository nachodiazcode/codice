package codice.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Abreviaturas al estilo Emmet para HTML, JSX y CSS: «ul>li.item$*3» se vuelve el marcado completo,
 * con campos para ir saltando con Tab. Sin interfaz: recibe texto y devuelve texto y posiciones.
 */
public final class Emmet {
    public enum Contexto { HTML, JSX, CSS }

    /** Un lugar donde queda el cursor; {@code inicio == fin} es un hueco vacío. */
    public record Campo(int inicio, int fin) {
        public boolean vacio() {
            return inicio == fin;
        }
    }

    /** Texto ya con la sangría puesta, campos en orden de recorrido y dónde acaba el cursor tras el último. */
    public record Expansion(String texto, List<Campo> campos, int fin) {
    }

    /** La abreviatura encontrada antes del cursor; {@code inicio} es la columna donde empieza. */
    public record Hallazgo(int inicio, String abreviatura, Expansion expansion) {
    }

    private Emmet() {
    }

    public static Contexto contexto(Lenguaje lenguaje) {
        if (lenguaje == null) {
            return null;
        }
        return switch (lenguaje) {
            case HTML, VUE, SVELTE, PHP -> Contexto.HTML;
            case JSX, TSX -> Contexto.JSX;
            case CSS, SASS, LESS -> Contexto.CSS;
            default -> null;
        };
    }

    /** null si la abreviatura no se entiende. {@code base} es la sangría de la línea donde se escribe. */
    public static Expansion expandir(String abreviatura, Contexto contexto, String unidad, String base) {
        if (abreviatura == null || abreviatura.isBlank() || contexto == null) {
            return null;
        }
        if (contexto == Contexto.CSS) {
            return EmmetCss.expandir(abreviatura, base);
        }
        try {
            Nodo raiz = new Lector(abreviatura, false).analizar();
            return dibujar(raiz, contexto, unidad, base);
        } catch (Invalida e) {
            return null;
        }
    }

    /** Si esa abreviatura merece expandirse con Tab: todas sus etiquetas son conocidas. */
    public static boolean reconocida(String abreviatura, Contexto contexto) {
        if (abreviatura == null || contexto == null) {
            return false;
        }
        if (contexto == Contexto.CSS) {
            return EmmetCss.reconocida(abreviatura);
        }
        try {
            return todasConocidas(new Lector(abreviatura, false).analizar(), contexto);
        } catch (Invalida e) {
            return false;
        }
    }

    /** Si trae operadores: la vista previa solo aparece entonces, para no estorbar al escribir prosa. */
    public static boolean conOperadores(String abreviatura, Contexto contexto) {
        if (abreviatura == null) {
            return false;
        }
        if (contexto == Contexto.CSS) {
            return EmmetCss.conOperadores(abreviatura);
        }
        if (abreviatura.equals("!")) {
            return true;
        }
        for (int i = 0; i < abreviatura.length(); i++) {
            if (">+*.#[{(^:".indexOf(abreviatura.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Busca la abreviatura que termina en la columna del cursor y que se puede expandir. */
    public static Hallazgo buscar(String linea, int columna, Contexto contexto, String unidad, String base) {
        if (linea == null || contexto == null) {
            return null;
        }
        String antes = linea.substring(0, Math.max(0, Math.min(columna, linea.length())));
        int desde = inicioCandidato(antes, contexto);
        if (desde < 0) {
            return null;
        }
        if (antes.length() - desde > 200 || desde >= antes.length() || !puedeEmpezar(antes.charAt(desde), contexto)) {
            return null;
        }
        if (contexto == Contexto.CSS) {
            // Solo al empezar una declaración: en «display: fl» la «fl» es un valor, no una abreviatura.
            String previo = antes.substring(0, desde).strip();
            if (!(previo.isEmpty() || previo.endsWith(";") || previo.endsWith("{") || previo.endsWith("}"))) {
                return null;
            }
        }
        // Una abreviatura empieza donde empieza lo escrito: partirla por la mitad convertiría «texto.otro» en «.otro».
        String candidata = antes.substring(desde);
        if (!reconocida(candidata, contexto)) {
            return null;
        }
        Expansion e = expandir(candidata, contexto, unidad, base);
        return e == null ? null : new Hallazgo(desde, candidata, e);
    }

    /**
     * Envolver: la abreviatura rodea el texto, que va dentro del último elemento. Con «*» sin número
     * (por ejemplo «ul>li*») se repite el elemento por cada línea del texto.
     */
    public static Expansion envolver(String abreviatura, String contenido, Contexto contexto, String unidad,
                                     String base) {
        if (abreviatura == null || abreviatura.isBlank() || contenido == null || contexto == null
                || contexto == Contexto.CSS) {
            return null;
        }
        try {
            Nodo raiz = new Lector(abreviatura, true).analizar();
            Nodo destino = raiz.hijos.get(raiz.hijos.size() - 1);
            while (!destino.hijos.isEmpty()) {
                destino = destino.hijos.get(destino.hijos.size() - 1);
            }
            if (destino.grupo) {
                return null;
            }
            List<String> lineas = lineasDeContenido(contenido);
            if (destino.porLinea) {
                List<String> utiles = lineas.stream().map(String::strip).filter(l -> !l.isEmpty()).toList();
                if (utiles.isEmpty()) {
                    return null;
                }
                destino.repetir = utiles.size();
                destino.lineas = utiles;
            } else {
                destino.contenido = lineas;
            }
            return dibujar(raiz, contexto, unidad, base);
        } catch (Invalida e) {
            return null;
        }
    }

    private static List<String> lineasDeContenido(String contenido) {
        List<String> lineas = new ArrayList<>(List.of(contenido.replace("\r\n", "\n").split("\n", -1)));
        while (!lineas.isEmpty() && lineas.get(lineas.size() - 1).isBlank()) {
            lineas.remove(lineas.size() - 1);
        }
        while (!lineas.isEmpty() && lineas.get(0).isBlank()) {
            lineas.remove(0);
        }
        int comun = Integer.MAX_VALUE;
        for (String l : lineas) {
            if (!l.isBlank()) {
                int n = 0;
                while (n < l.length() && (l.charAt(n) == ' ' || l.charAt(n) == '\t')) {
                    n++;
                }
                comun = Math.min(comun, n);
            }
        }
        List<String> salida = new ArrayList<>();
        for (String l : lineas) {
            salida.add(l.isBlank() ? "" : l.substring(Math.min(comun == Integer.MAX_VALUE ? 0 : comun, l.length())));
        }
        return salida;
    }

    // ---------------------------------------------------------------- búsqueda de la abreviatura

    private static int inicioCandidato(String antes, Contexto contexto) {
        int profundidad = 0;
        int i = antes.length();
        while (i > 0) {
            char c = antes.charAt(i - 1);
            if (c == ']' || c == '}' || c == ')') {
                profundidad++;
            } else if (c == '[' || c == '{' || c == '(') {
                if (profundidad == 0) {
                    break;
                }
                profundidad--;
            } else if (profundidad == 0) {
                if (Character.isWhitespace(c)) {
                    break;
                }
                if (contexto != Contexto.CSS && "\"'=".indexOf(c) >= 0) {
                    // Detrás hay un atributo o una cita sin cerrar: ahí no se expande.
                    return -1;
                }
                if (contexto == Contexto.CSS ? (c == ';' || c == '{' || c == '}' || c == ',')
                        : "<`;,".indexOf(c) >= 0) {
                    break;
                }
            }
            i--;
        }
        if (contexto != Contexto.CSS && i > 0 && antes.charAt(i - 1) == '<') {
            // Detrás hay una etiqueta ya escrita: la abreviatura empieza después de su «>».
            int cierre = antes.indexOf('>', i);
            if (cierre < 0) {
                return -1;
            }
            return cierre + 1;
        }
        return i;
    }

    private static boolean puedeEmpezar(char c, Contexto contexto) {
        if (contexto == Contexto.CSS) {
            return Character.isLetter(c) || c == '-' || c == '!';
        }
        return Character.isLetter(c) || c == '.' || c == '#' || c == '(' || c == '[' || c == '{' || c == '!';
    }

    // ---------------------------------------------------------------- análisis

    private static final class Invalida extends RuntimeException {
        Invalida() {
            super(null, null, false, false);
        }
    }

    private record Atributo(String nombre, String valor, boolean crudo) {
    }

    private static final class Nodo {
        String nombre;
        String id;
        final List<String> clases = new ArrayList<>();
        final List<Atributo> atributos = new ArrayList<>();
        String texto;
        int repetir = 1;
        boolean porLinea;
        boolean grupo;
        final List<Nodo> hijos = new ArrayList<>();
        List<String> contenido;
        List<String> lineas;
    }

    private static final class Lector {
        private final String s;
        private final boolean envolviendo;
        private int i;

        Lector(String s, boolean envolviendo) {
            this.s = s;
            this.envolviendo = envolviendo;
        }

        Nodo analizar() {
            Nodo raiz = secuencia(false);
            if (i < s.length()) {
                throw new Invalida();
            }
            return raiz;
        }

        private boolean fin() {
            return i >= s.length();
        }

        private Nodo secuencia(boolean enGrupo) {
            Nodo raiz = new Nodo();
            raiz.grupo = true;
            Nodo padre = raiz;
            while (true) {
                Nodo n = termino();
                padre.hijos.add(n);
                Nodo ultimo = n;
                if (fin()) {
                    break;
                }
                char c = s.charAt(i);
                if (c == ')') {
                    if (!enGrupo) {
                        throw new Invalida();
                    }
                    break;
                }
                if (c == '>') {
                    i++;
                    if (ultimo.grupo) {
                        throw new Invalida();
                    }
                    padre = ultimo;
                } else if (c == '+') {
                    i++;
                    if (fin() && expandirFinal(ultimo)) {
                        break;
                    }
                    if (fin()) {
                        throw new Invalida();
                    }
                } else if (c == '^') {
                    while (!fin() && s.charAt(i) == '^') {
                        i++;
                        padre = padreDe(raiz, padre);
                    }
                    if (!fin() && s.charAt(i) == '+') {
                        i++;
                    }
                } else {
                    throw new Invalida();
                }
            }
            return raiz;
        }

        /** El elemento del que cuelga {@code hijo}, buscando desde la raíz; la raíz si ya está arriba. */
        private static Nodo padreDe(Nodo raiz, Nodo hijo) {
            if (hijo == raiz) {
                return raiz;
            }
            Nodo encontrado = buscarPadre(raiz, hijo);
            return encontrado == null ? raiz : encontrado;
        }

        private static Nodo buscarPadre(Nodo desde, Nodo hijo) {
            for (Nodo n : desde.hijos) {
                if (n == hijo) {
                    return desde;
                }
                Nodo dentro = buscarPadre(n, hijo);
                if (dentro != null) {
                    return dentro;
                }
            }
            return null;
        }

        /** «ul+», «table+»…: al final de la abreviatura traen sus hijos de siempre. */
        private boolean expandirFinal(Nodo n) {
            if (n.nombre == null || !n.hijos.isEmpty()) {
                return false;
            }
            switch (n.nombre.toLowerCase(Locale.ROOT)) {
                case "ul", "ol" -> n.hijos.add(hijo("li"));
                case "table" -> {
                    Nodo tr = hijo("tr");
                    tr.hijos.add(hijo("td"));
                    n.hijos.add(tr);
                }
                case "tr" -> n.hijos.add(hijo("td"));
                case "select" -> n.hijos.add(hijo("option"));
                case "dl" -> {
                    n.hijos.add(hijo("dt"));
                    n.hijos.add(hijo("dd"));
                }
                default -> {
                    return false;
                }
            }
            return true;
        }

        private static Nodo hijo(String nombre) {
            Nodo n = new Nodo();
            n.nombre = nombre;
            return n;
        }

        private Nodo termino() {
            if (!fin() && s.charAt(i) == '(') {
                i++;
                Nodo grupo = secuencia(true);
                if (fin() || s.charAt(i) != ')') {
                    throw new Invalida();
                }
                i++;
                multiplicador(grupo);
                return grupo;
            }
            return elemento();
        }

        private Nodo elemento() {
            Nodo n = new Nodo();
            int inicio = i;
            if (!fin() && (Character.isLetter(s.charAt(i)) || s.charAt(i) == '!')) {
                n.nombre = nombre();
            }
            boolean seguir = true;
            while (seguir && !fin()) {
                switch (s.charAt(i)) {
                    case '#' -> {
                        i++;
                        String id = identificador();
                        if (id.isEmpty()) {
                            throw new Invalida();
                        }
                        n.id = id;
                    }
                    case '.' -> {
                        i++;
                        String clase = identificador();
                        if (clase.isEmpty()) {
                            throw new Invalida();
                        }
                        n.clases.add(clase);
                    }
                    case '[' -> {
                        i++;
                        atributos(n);
                    }
                    case '{' -> {
                        i++;
                        n.texto = textoLlaves();
                    }
                    case '*' -> {
                        multiplicador(n);
                        seguir = false;
                    }
                    default -> seguir = false;
                }
            }
            if (i == inicio) {
                throw new Invalida();
            }
            return n;
        }

        private void multiplicador(Nodo n) {
            if (fin() || s.charAt(i) != '*') {
                return;
            }
            i++;
            int d = i;
            while (d < s.length() && Character.isDigit(s.charAt(d))) {
                d++;
            }
            if (d == i) {
                if (!envolviendo) {
                    throw new Invalida();
                }
                n.porLinea = true;
                return;
            }
            n.repetir = Math.min(500, Integer.parseInt(s.substring(i, d)));
            if (n.repetir < 1) {
                throw new Invalida();
            }
            i = d;
        }

        private String nombre() {
            int inicio = i;
            if (s.charAt(i) == '!') {
                i++;
                return "!";
            }
            while (!fin() && (Character.isLetterOrDigit(s.charAt(i)) || "-:$".indexOf(s.charAt(i)) >= 0)) {
                i++;
            }
            String nombre = s.substring(inicio, i);
            // «a:» sin nada detrás no es un alias.
            if (nombre.endsWith(":") || nombre.endsWith("-")) {
                throw new Invalida();
            }
            return nombre;
        }

        private String identificador() {
            int inicio = i;
            if (fin() || !(Character.isLetter(s.charAt(i)) || "_$-".indexOf(s.charAt(i)) >= 0)) {
                return "";
            }
            while (!fin() && (Character.isLetterOrDigit(s.charAt(i)) || "_$-@".indexOf(s.charAt(i)) >= 0)) {
                i++;
            }
            return s.substring(inicio, i);
        }

        private String textoLlaves() {
            StringBuilder sb = new StringBuilder();
            int profundidad = 1;
            while (!fin()) {
                char c = s.charAt(i++);
                if (c == '\\' && !fin()) {
                    sb.append(s.charAt(i++));
                    continue;
                }
                if (c == '{') {
                    profundidad++;
                } else if (c == '}' && --profundidad == 0) {
                    return sb.toString();
                }
                sb.append(c);
            }
            throw new Invalida();
        }

        private void atributos(Nodo n) {
            while (true) {
                while (!fin() && s.charAt(i) == ' ') {
                    i++;
                }
                if (fin()) {
                    throw new Invalida();
                }
                if (s.charAt(i) == ']') {
                    i++;
                    return;
                }
                int inicio = i;
                while (!fin() && " =]".indexOf(s.charAt(i)) < 0) {
                    i++;
                }
                String nombre = s.substring(inicio, i);
                if (nombre.isEmpty()) {
                    throw new Invalida();
                }
                if (!fin() && s.charAt(i) == '=') {
                    i++;
                    if (fin()) {
                        throw new Invalida();
                    }
                    char c = s.charAt(i);
                    if (c == '"' || c == '\'') {
                        int cierre = s.indexOf(c, i + 1);
                        if (cierre < 0) {
                            throw new Invalida();
                        }
                        n.atributos.add(new Atributo(nombre, s.substring(i + 1, cierre), false));
                        i = cierre + 1;
                    } else if (c == '{') {
                        int profundidad = 0;
                        int j = i;
                        do {
                            if (s.charAt(j) == '{') {
                                profundidad++;
                            } else if (s.charAt(j) == '}') {
                                profundidad--;
                            }
                            j++;
                        } while (profundidad > 0 && j < s.length());
                        if (profundidad != 0) {
                            throw new Invalida();
                        }
                        n.atributos.add(new Atributo(nombre, s.substring(i + 1, j - 1), true));
                        i = j;
                    } else {
                        int j = i;
                        while (j < s.length() && " ]".indexOf(s.charAt(j)) < 0) {
                            j++;
                        }
                        n.atributos.add(new Atributo(nombre, s.substring(i, j), false));
                        i = j;
                    }
                } else {
                    n.atributos.add(new Atributo(nombre, null, false));
                }
            }
        }
    }

    // ---------------------------------------------------------------- tablas

    private record Alias(String etiqueta, String[][] atributos, boolean documento) {
    }

    private static Alias alias(String etiqueta, String... pares) {
        String[][] atributos = new String[pares.length / 2][];
        for (int k = 0; k < atributos.length; k++) {
            atributos[k] = new String[] {pares[2 * k], pares[2 * k + 1]};
        }
        return new Alias(etiqueta, atributos, false);
    }

    private static final Map<String, Alias> ALIAS = new LinkedHashMap<>();

    static {
        ALIAS.put("a", alias("a", "href", ""));
        ALIAS.put("a:link", alias("a", "href", "~http://"));
        ALIAS.put("a:mail", alias("a", "href", "~mailto:"));
        ALIAS.put("a:tel", alias("a", "href", "~tel:+"));
        ALIAS.put("abbr", alias("abbr", "title", ""));
        ALIAS.put("acr", alias("acronym", "title", ""));
        ALIAS.put("adr", alias("address"));
        ALIAS.put("art", alias("article"));
        ALIAS.put("bq", alias("blockquote"));
        ALIAS.put("btn", alias("button"));
        ALIAS.put("btn:b", alias("button", "type", "button"));
        ALIAS.put("btn:r", alias("button", "type", "reset"));
        ALIAS.put("btn:s", alias("button", "type", "submit"));
        ALIAS.put("cap", alias("caption"));
        ALIAS.put("colg", alias("colgroup"));
        ALIAS.put("emb", alias("embed", "src", "", "type", ""));
        ALIAS.put("fig", alias("figure"));
        ALIAS.put("figc", alias("figcaption"));
        ALIAS.put("fset", alias("fieldset"));
        ALIAS.put("fst", alias("fieldset"));
        ALIAS.put("form", alias("form", "action", ""));
        ALIAS.put("form:get", alias("form", "action", "", "method", "get"));
        ALIAS.put("form:post", alias("form", "action", "", "method", "post"));
        ALIAS.put("ftr", alias("footer"));
        ALIAS.put("hdr", alias("header"));
        ALIAS.put("ifr", alias("iframe", "src", "", "frameborder", "0"));
        ALIAS.put("img", alias("img", "src", "", "alt", ""));
        ALIAS.put("input", alias("input", "type", "text"));
        ALIAS.put("inp", alias("input", "type", "text"));
        for (String[] tipo : new String[][] {
                {"text", "t"}, {"password", "p"}, {"hidden", "h"}, {"checkbox", "c"}, {"radio", "r"},
                {"email", "e"}, {"number", "n"}, {"date", "d"}, {"file", "f"}, {"search", "s?"}, {"tel", "tel"}}) {
            Alias a = alias("input", "type", tipo[0], "name", "");
            ALIAS.put("input:" + tipo[0], a);
            if (!tipo[1].endsWith("?")) {
                ALIAS.put("input:" + tipo[1], a);
            }
        }
        ALIAS.put("input:submit", alias("input", "type", "submit", "value", ""));
        ALIAS.put("input:s", alias("input", "type", "submit", "value", ""));
        ALIAS.put("input:button", alias("input", "type", "button", "value", ""));
        ALIAS.put("input:b", alias("input", "type", "button", "value", ""));
        ALIAS.put("input:reset", alias("input", "type", "reset", "value", ""));
        ALIAS.put("input:image", alias("input", "type", "image", "src", "", "alt", ""));
        ALIAS.put("input:i", alias("input", "type", "image", "src", "", "alt", ""));
        ALIAS.put("label", alias("label", "for", ""));
        ALIAS.put("link", alias("link", "rel", "stylesheet", "href", ""));
        ALIAS.put("link:css", alias("link", "rel", "stylesheet", "href", "style.css"));
        ALIAS.put("link:favicon", alias("link", "rel", "shortcut icon", "type", "image/x-icon", "href", "favicon.ico"));
        ALIAS.put("meta:utf", alias("meta", "charset", "UTF-8"));
        ALIAS.put("meta:vp", alias("meta", "name", "viewport", "content", "width=device-width, initial-scale=1.0"));
        ALIAS.put("obj", alias("object", "data", "", "type", ""));
        ALIAS.put("opt", alias("option"));
        ALIAS.put("optg", alias("optgroup"));
        ALIAS.put("script:src", alias("script", "src", ""));
        ALIAS.put("sect", alias("section"));
        ALIAS.put("select", alias("select", "name", "", "id", ""));
        ALIAS.put("source", alias("source", "src", "", "type", ""));
        ALIAS.put("str", alias("strong"));
        ALIAS.put("tarea", alias("textarea", "name", "", "id", "", "cols", "30", "rows", "10"));
        ALIAS.put("textarea", alias("textarea", "name", "", "id", "", "cols", "30", "rows", "10"));
        ALIAS.put("audio", alias("audio", "src", ""));
        ALIAS.put("video", alias("video", "src", ""));
        Alias documento = new Alias("html", new String[0][], true);
        ALIAS.put("!", documento);
        ALIAS.put("doc", documento);
        ALIAS.put("html:5", documento);
    }

    private static final Set<String> ETIQUETAS = Set.of(
            "a", "abbr", "address", "article", "aside", "audio", "b", "bdi", "bdo", "blockquote", "body", "br",
            "button", "canvas", "caption", "cite", "code", "col", "colgroup", "data", "datalist", "dd", "del",
            "details", "dfn", "dialog", "div", "dl", "dt", "em", "embed", "fieldset", "figcaption", "figure",
            "footer", "form", "h1", "h2", "h3", "h4", "h5", "h6", "head", "header", "hgroup", "hr", "html", "i",
            "iframe", "img", "input", "ins", "kbd", "label", "legend", "li", "link", "main", "map", "mark", "menu",
            "meta", "meter", "nav", "noscript", "object", "ol", "optgroup", "option", "output", "p", "param",
            "picture", "pre", "progress", "q", "rp", "rt", "ruby", "s", "samp", "script", "section", "select",
            "slot", "small", "source", "span", "strong", "style", "sub", "summary", "sup", "svg", "table", "tbody",
            "td", "template", "textarea", "tfoot", "th", "thead", "time", "title", "tr", "track", "u", "ul", "var",
            "video", "wbr", "path", "circle", "rect", "line", "polygon", "g", "defs", "use", "center", "font");

    private static final Set<String> VACIAS = Set.of(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track",
            "wbr");

    private static final Set<String> EN_LINEA = Set.of(
            "a", "abbr", "acronym", "b", "bdo", "big", "br", "button", "cite", "code", "del", "dfn", "em", "font",
            "i", "img", "input", "ins", "kbd", "label", "map", "object", "q", "s", "samp", "select", "small",
            "span", "strike", "strong", "sub", "sup", "textarea", "tt", "u", "var", "mark", "time", "data");

    private static final Set<String> PADRE_EN_LINEA = Set.of(
            "p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "td", "th", "dt", "dd", "label", "button", "a", "span",
            "em", "b", "i", "strong", "legend", "caption", "summary", "figcaption", "title", "abbr", "cite", "code",
            "small", "q", "s", "u", "mark", "time");

    private static final Set<String> BOOLEANOS = Set.of(
            "async", "autofocus", "autoplay", "checked", "controls", "defer", "disabled", "hidden", "loop",
            "multiple", "muted", "novalidate", "open", "readonly", "required", "reversed", "selected");

    private static boolean todasConocidas(Nodo n, Contexto contexto) {
        if (!n.grupo && n.nombre != null) {
            String nombre = n.nombre.toLowerCase(Locale.ROOT);
            String sinNumero = nombre.replace('$', '1');
            boolean conocido = ALIAS.containsKey(nombre) || ETIQUETAS.contains(sinNumero) || esLorem(nombre)
                    || n.nombre.indexOf('-') > 0
                    || (contexto == Contexto.JSX && Character.isUpperCase(n.nombre.charAt(0)));
            if (!conocido) {
                return false;
            }
        }
        for (Nodo hijo : n.hijos) {
            if (!todasConocidas(hijo, contexto)) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- dibujo

    private record Cuenta(int indice, int total) {
    }

    private record Item(Nodo nodo, Cuenta cuenta) {
    }

    private static final class Salida {
        final StringBuilder sb = new StringBuilder();
        final List<Campo> campos = new ArrayList<>();
        final String unidad;
        final String base;
        final Contexto contexto;

        Salida(String unidad, String base, Contexto contexto) {
            this.unidad = unidad;
            this.base = base;
            this.contexto = contexto;
        }

        void salto(int nivel) {
            sb.append('\n').append(base);
            for (int k = 0; k < nivel; k++) {
                sb.append(unidad);
            }
        }

        void campo(String porDefecto) {
            int a = sb.length();
            sb.append(porDefecto);
            campos.add(new Campo(a, sb.length()));
        }
    }

    private static Expansion dibujar(Nodo raiz, Contexto contexto, String unidad, String base) {
        Salida o = new Salida(unidad == null ? "\t" : unidad, base == null ? "" : base, contexto);
        List<Item> items = aplanar(raiz.hijos, new Cuenta(1, 1));
        if (items.isEmpty()) {
            return null;
        }
        lista(items, 0, enLinea(items, null), null, o);
        return new Expansion(o.sb.toString(), List.copyOf(o.campos), o.sb.length());
    }

    private static List<Item> aplanar(List<Nodo> lista, Cuenta padre) {
        List<Item> salida = new ArrayList<>();
        for (Nodo n : lista) {
            for (int r = 1; r <= n.repetir; r++) {
                Cuenta c = n.repetir > 1 ? new Cuenta(r, n.repetir) : padre;
                if (n.grupo) {
                    salida.addAll(aplanar(n.hijos, c));
                } else {
                    salida.add(new Item(n, c));
                }
            }
        }
        return salida;
    }

    /** «{Hola}» sin etiqueta ni atributos es texto suelto, no un elemento. */
    private static boolean soloTexto(Nodo n) {
        return n.nombre == null && n.id == null && n.clases.isEmpty() && n.atributos.isEmpty() && n.texto != null;
    }

    private static boolean enLinea(List<Item> items, String padre) {
        for (Item it : items) {
            if (soloTexto(it.nodo()) || (it.nodo().nombre != null && esLorem(it.nodo().nombre))) {
                continue;
            }
            if (!EN_LINEA.contains(etiqueta(it.nodo(), padre).toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    private static String etiqueta(Nodo n, String padre) {
        if (n.nombre == null) {
            return implicita(padre);
        }
        Alias a = ALIAS.get(n.nombre.toLowerCase(Locale.ROOT));
        return a == null ? n.nombre : a.etiqueta();
    }

    private static String implicita(String padre) {
        if (padre == null) {
            return "div";
        }
        return switch (padre.toLowerCase(Locale.ROOT)) {
            case "ul", "ol" -> "li";
            case "table", "tbody", "thead", "tfoot" -> "tr";
            case "tr" -> "td";
            case "select", "optgroup", "datalist" -> "option";
            case "dl" -> "dt";
            case "colgroup" -> "col";
            default -> PADRE_EN_LINEA.contains(padre.toLowerCase(Locale.ROOT)) ? "span" : "div";
        };
    }

    private static void lista(List<Item> items, int nivel, boolean enLinea, String padre, Salida o) {
        for (int k = 0; k < items.size(); k++) {
            if (!enLinea && k > 0) {
                o.salto(nivel);
            }
            elemento(items.get(k), nivel, padre, o);
        }
    }

    private static void elemento(Item item, int nivel, String padre, Salida o) {
        Nodo n = item.nodo();
        Cuenta cuenta = item.cuenta();
        if (n.nombre != null && esLorem(n.nombre)) {
            o.sb.append(lorem(n.nombre, cuenta));
            return;
        }
        if (soloTexto(n)) {
            o.sb.append(numerar(n.texto, cuenta));
            return;
        }
        Alias alias = n.nombre == null ? null : ALIAS.get(n.nombre.toLowerCase(Locale.ROOT));
        if (alias != null && alias.documento()) {
            documento(o, nivel);
            return;
        }
        String etiqueta = numerar(etiqueta(n, padre), cuenta);
        boolean jsx = o.contexto == Contexto.JSX;

        Map<String, String[]> atributos = new LinkedHashMap<>();
        if (alias != null) {
            for (String[] par : alias.atributos()) {
                atributos.put(par[0], new String[] {par[1], "alias"});
            }
        }
        if (n.id != null) {
            atributos.put("id", new String[] {numerar(n.id, cuenta), "fijo"});
        }
        List<String> clases = new ArrayList<>();
        for (String clase : n.clases) {
            clases.add(numerar(clase, cuenta));
        }
        if (!clases.isEmpty()) {
            atributos.put("class", new String[] {String.join(" ", clases), "fijo"});
        }
        for (Atributo a : n.atributos) {
            if (a.nombre().equals("class") && a.valor() != null && !a.crudo() && atributos.containsKey("class")) {
                atributos.put("class", new String[] {atributos.get("class")[0] + " " + numerar(a.valor(), cuenta), "fijo"});
            } else if (a.valor() == null) {
                atributos.put(a.nombre(), new String[] {null, "bandera"});
            } else {
                atributos.put(a.nombre(), new String[] {a.crudo() ? a.valor() : numerar(a.valor(), cuenta),
                        a.crudo() ? "crudo" : "fijo"});
            }
        }

        o.sb.append('<').append(etiqueta);
        for (Map.Entry<String, String[]> e : atributos.entrySet()) {
            String nombre = jsx ? paraJsx(e.getKey()) : e.getKey();
            String valor = e.getValue()[0];
            String tipo = e.getValue()[1];
            o.sb.append(' ').append(nombre);
            if (tipo.equals("bandera")) {
                if (!BOOLEANOS.contains(e.getKey().toLowerCase(Locale.ROOT))) {
                    o.sb.append("=\"");
                    o.campo("");
                    o.sb.append('"');
                }
            } else if (tipo.equals("crudo")) {
                o.sb.append("={").append(valor).append('}');
            } else {
                o.sb.append("=\"");
                if (valor.isEmpty()) {
                    o.campo("");
                } else if (valor.startsWith("~")) {
                    o.campo(valor.substring(1));
                } else {
                    o.sb.append(valor);
                }
                o.sb.append('"');
            }
        }
        if (VACIAS.contains(etiqueta.toLowerCase(Locale.ROOT))) {
            o.sb.append(jsx ? " />" : ">");
            return;
        }
        o.sb.append('>');

        List<Item> hijos = aplanar(n.hijos, cuenta);
        List<String> contenido = n.lineas != null
                ? List.of(n.lineas.get(Math.min(n.lineas.size() - 1, Math.max(0, cuenta.indice() - 1))))
                : n.contenido;
        if (n.texto != null) {
            o.sb.append(numerar(n.texto, cuenta));
        }
        if (hijos.isEmpty()) {
            if (contenido != null && !contenido.isEmpty()) {
                if (contenido.size() == 1) {
                    o.sb.append(contenido.get(0).strip());
                } else {
                    for (String linea : contenido) {
                        o.salto(nivel + 1);
                        o.sb.append(linea);
                    }
                    o.salto(nivel);
                }
            } else if (n.texto == null) {
                o.campo("");
            }
        } else if (enLinea(hijos, etiqueta)) {
            lista(hijos, nivel, true, etiqueta, o);
        } else {
            o.salto(nivel + 1);
            lista(hijos, nivel + 1, false, etiqueta, o);
            o.salto(nivel);
        }
        o.sb.append("</").append(etiqueta).append('>');
    }

    private static String paraJsx(String atributo) {
        return switch (atributo) {
            case "class" -> "className";
            case "for" -> "htmlFor";
            case "tabindex" -> "tabIndex";
            case "colspan" -> "colSpan";
            case "rowspan" -> "rowSpan";
            default -> atributo;
        };
    }

    private static void documento(Salida o, int nivel) {
        String[] lineas = {
                "<!DOCTYPE html>",
                "<html lang=\"es\">",
                "<head>",
                "\t<meta charset=\"UTF-8\">",
                "\t<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">",
                "\t<title>@Documento@</title>",
                "</head>",
                "<body>",
                "\t@@",
                "</body>",
                "</html>"};
        for (int k = 0; k < lineas.length; k++) {
            if (k > 0) {
                o.salto(nivel);
            }
            String linea = lineas[k];
            int tabs = 0;
            while (tabs < linea.length() && linea.charAt(tabs) == '\t') {
                tabs++;
            }
            for (int t = 0; t < tabs; t++) {
                o.sb.append(o.unidad);
            }
            linea = linea.substring(tabs);
            int marca = linea.indexOf('@');
            if (marca < 0) {
                o.sb.append(linea);
            } else {
                int cierre = linea.indexOf('@', marca + 1);
                o.sb.append(linea, 0, marca);
                o.campo(linea.substring(marca + 1, cierre));
                o.sb.append(linea.substring(cierre + 1));
            }
        }
    }

    // ---------------------------------------------------------------- numeración y texto de relleno

    private static String numerar(String s, Cuenta c) {
        if (s == null || s.indexOf('$') < 0) {
            return s;
        }
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char ch = s.charAt(i);
            if (ch != '$') {
                out.append(ch);
                i++;
                continue;
            }
            int j = i;
            while (j < s.length() && s.charAt(j) == '$') {
                j++;
            }
            int ancho = j - i;
            boolean inverso = false;
            int inicio = 1;
            if (j < s.length() && s.charAt(j) == '@') {
                int k = j + 1;
                if (k < s.length() && s.charAt(k) == '-') {
                    inverso = true;
                    k++;
                }
                int d = k;
                while (d < s.length() && Character.isDigit(s.charAt(d))) {
                    d++;
                }
                if (d > k) {
                    inicio = Integer.parseInt(s.substring(k, d));
                }
                j = d;
            }
            int valor = inverso ? inicio + c.total() - c.indice() : inicio + c.indice() - 1;
            out.append(String.format("%0" + ancho + "d", valor));
            i = j;
        }
        return out.toString();
    }

    private static final String[] LATIN = ("lorem ipsum dolor sit amet consectetur adipisicing elit sed do eiusmod "
            + "tempor incididunt ut labore et dolore magna aliqua enim ad minim veniam quis nostrud exercitation "
            + "ullamco laboris nisi aliquip ex ea commodo consequat duis aute irure in reprehenderit voluptate "
            + "velit esse cillum fugiat nulla pariatur excepteur sint occaecat cupidatat non proident sunt culpa "
            + "qui officia deserunt mollit anim id est laborum").split(" ");

    private static final String[] ESPANOL = ("el equipo escribe código claro y ordenado cada día para que el "
            + "proyecto crezca sin prisa pero sin pausa porque las buenas ideas necesitan tiempo espacio y "
            + "cuidado mientras la luz entra por la ventana una taza de café espera sobre la mesa y la pantalla "
            + "muestra líneas que se vuelven pequeñas historias de trabajo compartido entre personas que "
            + "aprenden probando equivocándose y mejorando").split(" ");

    private static boolean esLorem(String nombre) {
        return nombre.toLowerCase(Locale.ROOT).matches("(lorem|ipsum)\\d*|texto\\d+");
    }

    private static String lorem(String nombre, Cuenta cuenta) {
        String minuscula = nombre.toLowerCase(Locale.ROOT);
        boolean espanol = minuscula.startsWith("texto");
        String digitos = minuscula.replaceAll("\\D", "");
        int palabras = digitos.isEmpty() ? 30 : Math.max(1, Math.min(500, Integer.parseInt(digitos)));
        String[] fuente = espanol ? ESPANOL : LATIN;
        // Cada copia empieza en otro punto para que «p*3>lorem5» no repita el mismo texto.
        int desde = espanol ? 0 : (cuenta.indice() - 1) * 7 % fuente.length;
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < palabras; k++) {
            String palabra = fuente[(desde + k) % fuente.length];
            if (k == 0) {
                palabra = Character.toUpperCase(palabra.charAt(0)) + palabra.substring(1);
            }
            sb.append(k == 0 ? "" : " ").append(palabra);
        }
        return sb.append('.').toString();
    }
}
