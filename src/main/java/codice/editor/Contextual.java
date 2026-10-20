package codice.editor;

import codice.editor.Vocabulario.Opcion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sugerencias que dependen de dónde está el cursor: en CSS, propiedades y luego los valores de esa propiedad;
 * en HTML, etiquetas tras «&lt;» y atributos dentro de la etiqueta; tras un punto, los métodos más usados.
 * Las inserciones con «${cursor}» se insertan como fragmentos, con el cursor donde hace falta.
 */
public final class Contextual {
    private static final int MAXIMO = 14;

    private Contextual() {
    }

    /**
     * {@code null} si no hay contexto que aplicar (se usan las palabras de siempre); una lista, aunque vacía,
     * cuando el contexto manda: dentro del valor de un atributo no conviene sugerir palabras sueltas.
     */
    public static List<Opcion> sugerir(Lenguaje lenguaje, String prefijo, String alrededor) {
        if (lenguaje == null || prefijo == null || alrededor == null || !alrededor.endsWith(prefijo)) {
            return null;
        }
        String antes = alrededor.substring(0, alrededor.length() - prefijo.length());
        return switch (lenguaje) {
            case CSS, SASS, LESS -> css(prefijo, antes);
            case HTML, VUE, SVELTE -> html(lenguaje, prefijo, antes);
            case JSX, TSX -> jsx(prefijo, antes);
            case JAVASCRIPT, TYPESCRIPT -> miembros(prefijo, antes, JS_MIEMBROS);
            case PYTHON -> miembros(prefijo, antes, PY_MIEMBROS);
            case JAVA -> miembros(prefijo, antes, JAVA_MIEMBROS);
            default -> null;
        };
    }

    // ---------------------------------------------------------------- CSS

    private static final List<String> CSS_PROPIEDADES = List.of(
            "align-content", "align-items", "align-self", "animation", "animation-delay", "animation-duration",
            "animation-name", "aspect-ratio", "background", "background-color", "background-image",
            "background-position", "background-repeat", "background-size", "border", "border-bottom",
            "border-collapse", "border-color", "border-left", "border-radius", "border-right", "border-style",
            "border-top", "border-width", "bottom", "box-shadow", "box-sizing", "color", "column-gap", "content",
            "cursor", "display", "filter", "flex", "flex-basis", "flex-direction", "flex-grow", "flex-shrink",
            "flex-wrap", "float", "font-family", "font-size", "font-style", "font-weight", "gap", "grid",
            "grid-area", "grid-column", "grid-row", "grid-template-areas", "grid-template-columns",
            "grid-template-rows", "height", "inset", "justify-content", "justify-items", "left", "letter-spacing",
            "line-height", "list-style", "margin", "margin-bottom", "margin-inline", "margin-left", "margin-right",
            "margin-top", "max-height", "max-width", "min-height", "min-width", "object-fit", "opacity", "order",
            "outline", "overflow", "overflow-x", "overflow-y", "padding", "padding-bottom", "padding-inline",
            "padding-left", "padding-right", "padding-top", "place-items", "pointer-events", "position",
            "resize", "right", "row-gap", "scroll-behavior", "text-align", "text-decoration", "text-overflow",
            "text-shadow", "text-transform", "top", "transform", "transition", "user-select", "vertical-align",
            "visibility", "white-space", "width", "word-break", "z-index");

    private static final Map<String, List<String>> CSS_VALORES = Map.ofEntries(
            Map.entry("display", List.of("block", "inline", "inline-block", "flex", "inline-flex", "grid", "none",
                    "contents", "table")),
            Map.entry("position", List.of("static", "relative", "absolute", "fixed", "sticky")),
            Map.entry("flex-direction", List.of("row", "row-reverse", "column", "column-reverse")),
            Map.entry("flex-wrap", List.of("nowrap", "wrap", "wrap-reverse")),
            Map.entry("justify-content", List.of("flex-start", "flex-end", "center", "space-between", "space-around",
                    "space-evenly")),
            Map.entry("align-items", List.of("stretch", "flex-start", "flex-end", "center", "baseline")),
            Map.entry("text-align", List.of("left", "right", "center", "justify")),
            Map.entry("overflow", List.of("visible", "hidden", "scroll", "auto")),
            Map.entry("cursor", List.of("pointer", "default", "text", "move", "not-allowed", "grab")),
            Map.entry("visibility", List.of("visible", "hidden")),
            Map.entry("font-weight", List.of("normal", "bold", "lighter", "bolder", "400", "500", "600", "700")),
            Map.entry("font-style", List.of("normal", "italic", "oblique")),
            Map.entry("text-decoration", List.of("none", "underline", "line-through", "overline")),
            Map.entry("text-transform", List.of("none", "uppercase", "lowercase", "capitalize")),
            Map.entry("box-sizing", List.of("border-box", "content-box")),
            Map.entry("white-space", List.of("normal", "nowrap", "pre", "pre-wrap")),
            Map.entry("background-repeat", List.of("no-repeat", "repeat", "repeat-x", "repeat-y")),
            Map.entry("background-size", List.of("cover", "contain", "auto")),
            Map.entry("object-fit", List.of("cover", "contain", "fill", "none")),
            Map.entry("float", List.of("left", "right", "none")),
            Map.entry("border-style", List.of("solid", "dashed", "dotted", "double", "none")),
            Map.entry("pointer-events", List.of("auto", "none")),
            Map.entry("user-select", List.of("auto", "none", "text", "all")),
            Map.entry("scroll-behavior", List.of("auto", "smooth")),
            Map.entry("text-overflow", List.of("clip", "ellipsis")),
            Map.entry("resize", List.of("none", "both", "horizontal", "vertical")),
            Map.entry("color", List.of("currentColor", "transparent", "black", "white", "red", "blue", "gray")),
            Map.entry("background-color", List.of("transparent", "currentColor", "black", "white", "red", "blue",
                    "gray")));

    private static final List<String> CSS_GENERICOS = List.of("inherit", "initial", "unset", "revert");

    private static List<Opcion> css(String prefijo, String antes) {
        int llaves = 0;
        for (int i = 0; i < antes.length(); i++) {
            char c = antes.charAt(i);
            if (c == '{') {
                llaves++;
            } else if (c == '}') {
                llaves--;
            }
        }
        if (llaves <= 0) {
            return null;
        }
        int inicio = Math.max(antes.lastIndexOf(';'), Math.max(antes.lastIndexOf('{'), antes.lastIndexOf('}')));
        String declaracion = antes.substring(inicio + 1);
        int dosPuntos = declaracion.indexOf(':');
        String minuscula = prefijo.toLowerCase(Locale.ROOT);
        List<Opcion> salida = new ArrayList<>();
        if (dosPuntos >= 0) {
            String propiedad = declaracion.substring(0, dosPuntos).strip().toLowerCase(Locale.ROOT);
            if (!CSS_PROPIEDADES.contains(propiedad)) {
                return null;
            }
            List<String> valores = new ArrayList<>(CSS_VALORES.getOrDefault(propiedad, List.of()));
            valores.addAll(CSS_GENERICOS);
            for (String valor : valores) {
                if (valor.toLowerCase(Locale.ROOT).startsWith(minuscula) && !valor.equalsIgnoreCase(prefijo)) {
                    salida.add(new Opcion(valor, "valor de " + propiedad, valor));
                }
            }
            return salida;
        }
        for (String propiedad : CSS_PROPIEDADES) {
            if (propiedad.startsWith(minuscula) && !propiedad.equals(minuscula) && salida.size() < MAXIMO) {
                salida.add(new Opcion(propiedad, "propiedad", propiedad + ": ${cursor};"));
            }
        }
        return salida.isEmpty() ? null : salida;
    }

    // ---------------------------------------------------------------- HTML y JSX

    /** Las más usadas primero: «di» ofrece «div» antes que «dialog». */
    private static final List<String> ETIQUETAS = List.of(
            "div", "span", "p", "a", "ul", "li", "img", "button", "input", "form", "section", "header", "footer",
            "nav", "main", "h1", "h2", "h3", "h4", "h5", "h6", "label", "select", "option", "textarea", "table",
            "thead", "tbody", "tr", "td", "th", "article", "aside", "script", "style", "link", "meta", "title",
            "head", "body", "html", "br", "hr", "ol", "strong", "em", "i", "small", "code", "pre", "blockquote",
            "figure", "figcaption", "picture", "source", "video", "audio", "canvas", "svg", "iframe", "details",
            "summary", "dialog", "fieldset", "legend", "template");

    private static final Map<String, String> VACIAS = Map.of(
            "br", "br>", "hr", "hr>",
            "img", "img src=\"${cursor}\" alt=\"\">",
            "input", "input type=\"${cursor}\">",
            "link", "link rel=\"stylesheet\" href=\"${cursor}\">",
            "meta", "meta name=\"${cursor}\" content=\"\">",
            "source", "source src=\"${cursor}\" type=\"\">");

    private static final List<String> ATRIBUTOS_GLOBALES = List.of(
            "class", "id", "style", "title", "lang", "hidden", "tabindex", "role", "aria-label", "aria-hidden",
            "aria-describedby", "contenteditable", "draggable", "data-");

    private static final Map<String, List<String>> ATRIBUTOS = Map.ofEntries(
            Map.entry("a", List.of("href", "target", "rel", "download", "hreflang")),
            Map.entry("img", List.of("src", "alt", "width", "height", "loading", "srcset", "sizes")),
            Map.entry("input", List.of("type", "name", "value", "placeholder", "required", "disabled", "readonly",
                    "checked", "min", "max", "step", "pattern", "autocomplete", "maxlength")),
            Map.entry("button", List.of("type", "disabled", "name", "value")),
            Map.entry("form", List.of("action", "method", "enctype", "novalidate")),
            Map.entry("label", List.of("for")),
            Map.entry("select", List.of("name", "required", "multiple", "disabled")),
            Map.entry("option", List.of("value", "selected", "disabled")),
            Map.entry("textarea", List.of("name", "rows", "cols", "placeholder", "required", "maxlength")),
            Map.entry("script", List.of("src", "defer", "async", "type")),
            Map.entry("link", List.of("rel", "href", "type", "media")),
            Map.entry("meta", List.of("name", "content", "charset", "property")),
            Map.entry("iframe", List.of("src", "title", "allow", "loading")),
            Map.entry("video", List.of("src", "controls", "autoplay", "loop", "muted", "poster", "preload")),
            Map.entry("audio", List.of("src", "controls", "autoplay", "loop", "muted", "preload")),
            Map.entry("td", List.of("colspan", "rowspan")),
            Map.entry("th", List.of("colspan", "rowspan", "scope")),
            Map.entry("svg", List.of("viewBox", "xmlns", "width", "height", "fill")));

    private static final Set<String> BOOLEANOS = Set.of(
            "hidden", "required", "disabled", "readonly", "checked", "multiple", "selected", "defer", "async",
            "controls", "autoplay", "loop", "muted", "novalidate");

    private static final List<String> VUE_DIRECTIVAS = List.of(
            "v-if", "v-else-if", "v-else", "v-for", "v-model", "v-show", ":key", ":class", ":src", ":href",
            "@click", "@input", "@submit");

    private static final List<String> SVELTE_DIRECTIVAS = List.of(
            "on:click", "on:input", "on:submit", "bind:value", "bind:checked", "class:", "use:");

    private static final List<String> JSX_ATRIBUTOS = List.of(
            "className", "onClick", "onChange", "onSubmit", "onInput", "onKeyDown", "onFocus", "onBlur",
            "htmlFor", "key", "ref", "style", "value", "defaultValue", "disabled", "placeholder", "href", "src",
            "alt", "type", "name", "id", "aria-label", "role", "tabIndex");

    private static final Set<String> JSX_FUNCIONES = Set.of(
            "onClick", "onChange", "onSubmit", "onInput", "onKeyDown", "onFocus", "onBlur", "style", "key", "ref");

    /** Texto de la etiqueta abierta tras el último «<», o null si el cursor no está dentro de una. */
    private static String etiquetaAbierta(String antes) {
        int menor = antes.lastIndexOf('<');
        if (menor < 0 || menor < antes.lastIndexOf('>')) {
            return null;
        }
        return antes.substring(menor + 1);
    }

    private static List<Opcion> html(Lenguaje lenguaje, String prefijo, String antes) {
        String abierta = etiquetaAbierta(antes);
        if (abierta == null || abierta.startsWith("/") || abierta.startsWith("!")) {
            return null;
        }
        String minuscula = prefijo.toLowerCase(Locale.ROOT);
        List<Opcion> salida = new ArrayList<>();
        if (abierta.isEmpty()) {
            for (String etiqueta : ETIQUETAS) {
                if (etiqueta.startsWith(minuscula) && !etiqueta.equals(minuscula) && salida.size() < MAXIMO) {
                    String plantilla = VACIAS.containsKey(etiqueta) ? VACIAS.get(etiqueta)
                            : etiqueta + ">${cursor}</" + etiqueta + ">";
                    salida.add(new Opcion(etiqueta, "etiqueta", plantilla));
                }
            }
            return salida.isEmpty() ? null : salida;
        }
        if (abierta.chars().filter(c -> c == '"').count() % 2 == 1) {
            return List.of();
        }
        String nombre = abierta.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        List<String> candidatos = new ArrayList<>(ATRIBUTOS.getOrDefault(nombre, List.of()));
        candidatos.addAll(ATRIBUTOS_GLOBALES);
        if (lenguaje == Lenguaje.VUE) {
            candidatos.addAll(VUE_DIRECTIVAS);
        } else if (lenguaje == Lenguaje.SVELTE) {
            candidatos.addAll(SVELTE_DIRECTIVAS);
        }
        for (String atributo : candidatos) {
            if (atributo.toLowerCase(Locale.ROOT).startsWith(minuscula) && !atributo.equalsIgnoreCase(prefijo)
                    && salida.size() < MAXIMO && abierta.indexOf(" " + atributo + "=") < 0) {
                salida.add(new Opcion(atributo, "atributo de " + nombre, plantillaAtributo(atributo, lenguaje)));
            }
        }
        return salida;
    }

    private static String plantillaAtributo(String atributo, Lenguaje lenguaje) {
        if (BOOLEANOS.contains(atributo)) {
            return atributo;
        }
        if (atributo.endsWith("-") || atributo.endsWith(":")) {
            return atributo + "${cursor}";
        }
        if (lenguaje == Lenguaje.SVELTE && atributo.contains(":")) {
            return atributo + "={${cursor}}";
        }
        return atributo + "=\"${cursor}\"";
    }

    private static List<Opcion> jsx(String prefijo, String antes) {
        int menor = antes.lastIndexOf('<');
        if (menor < 0 || menor + 1 >= antes.length() || !Character.isLetter(antes.charAt(menor + 1))) {
            return miembros(prefijo, antes, JS_MIEMBROS);
        }
        String cola = antes.substring(menor + 1).replaceAll("\\{[^{}]*}", "{}");
        if (cola.indexOf('>') >= 0 || cola.indexOf(';') >= 0 || cola.indexOf('(') >= 0 || cola.indexOf('{') >= 0
                || cola.chars().filter(c -> c == '"').count() % 2 == 1 || cola.matches("^\\S*$")) {
            return miembros(prefijo, antes, JS_MIEMBROS);
        }
        String minuscula = prefijo.toLowerCase(Locale.ROOT);
        List<Opcion> salida = new ArrayList<>();
        for (String atributo : JSX_ATRIBUTOS) {
            if (atributo.toLowerCase(Locale.ROOT).startsWith(minuscula) && !atributo.equalsIgnoreCase(prefijo)
                    && salida.size() < MAXIMO && cola.indexOf(" " + atributo + "=") < 0) {
                String plantilla = JSX_FUNCIONES.contains(atributo) ? atributo + "={${cursor}}"
                        : BOOLEANOS.contains(atributo) ? atributo : atributo + "=\"${cursor}\"";
                salida.add(new Opcion(atributo, "atributo de JSX", plantilla));
            }
        }
        return salida.isEmpty() ? null : salida;
    }

    // ---------------------------------------------------------------- métodos tras un punto

    private record Miembro(String nombre, String detalle, String plantilla) {
    }

    private static Miembro m(String nombre, String detalle, String plantilla) {
        return new Miembro(nombre, detalle, plantilla);
    }

    private static final List<Miembro> JS_MIEMBROS = List.of(
            m("map", "transforma cada elemento", "map((${elemento}) => ${cursor})"),
            m("filter", "filtra elementos", "filter((${elemento}) => ${cursor})"),
            m("find", "primer elemento que cumple", "find((${elemento}) => ${cursor})"),
            m("some", "alguno cumple", "some((${elemento}) => ${cursor})"),
            m("every", "todos cumplen", "every((${elemento}) => ${cursor})"),
            m("forEach", "recorre los elementos", "forEach((${elemento}) => {\n\t${cursor}\n})"),
            m("reduce", "resume en un valor", "reduce((${acumulado}, ${elemento}) => ${cursor}, ${inicial})"),
            m("push", "añade al final", "push(${cursor})"),
            m("includes", "contiene el valor", "includes(${cursor})"),
            m("join", "une en texto", "join(${cursor})"),
            m("slice", "copia un tramo", "slice(${cursor})"),
            m("splice", "quita o inserta", "splice(${cursor})"),
            m("sort", "ordena", "sort((${a}, ${b}) => ${cursor})"),
            m("indexOf", "posición del valor", "indexOf(${cursor})"),
            m("length", "cantidad", "length"),
            m("then", "al cumplirse la promesa", "then((${resultado}) => ${cursor})"),
            m("catch", "si la promesa falla", "catch((${error}) => ${cursor})"),
            m("finally", "al terminar la promesa", "finally(() => ${cursor})"),
            m("trim", "quita espacios", "trim()"),
            m("split", "parte un texto", "split(${cursor})"),
            m("replace", "reemplaza texto", "replace(${cursor})"),
            m("startsWith", "empieza con", "startsWith(${cursor})"),
            m("endsWith", "termina con", "endsWith(${cursor})"),
            m("toLowerCase", "a minúsculas", "toLowerCase()"),
            m("toUpperCase", "a mayúsculas", "toUpperCase()"),
            m("padStart", "rellena por delante", "padStart(${cursor})"),
            m("log", "escribe en la consola", "log(${cursor})"),
            m("error", "error en la consola", "error(${cursor})"),
            m("querySelector", "busca un elemento", "querySelector('${cursor}')"),
            m("querySelectorAll", "busca varios elementos", "querySelectorAll('${cursor}')"),
            m("getElementById", "elemento por identificador", "getElementById('${cursor}')"),
            m("addEventListener", "reacciona a un evento", "addEventListener('${evento}', (${e}) => {\n\t${cursor}\n})"),
            m("classList", "clases del elemento", "classList"),
            m("textContent", "texto del elemento", "textContent"),
            m("keys", "claves de un objeto", "keys(${cursor})"),
            m("values", "valores de un objeto", "values(${cursor})"),
            m("entries", "pares clave-valor", "entries(${cursor})"),
            m("stringify", "objeto a JSON", "stringify(${cursor})"),
            m("parse", "JSON a objeto", "parse(${cursor})"));

    private static final List<Miembro> PY_MIEMBROS = List.of(
            m("append", "añade al final", "append(${cursor})"),
            m("extend", "añade varios", "extend(${cursor})"),
            m("items", "pares clave-valor", "items()"),
            m("keys", "claves", "keys()"),
            m("values", "valores", "values()"),
            m("get", "valor o por defecto", "get(${cursor})"),
            m("join", "une en texto", "join(${cursor})"),
            m("split", "parte un texto", "split(${cursor})"),
            m("strip", "quita espacios", "strip()"),
            m("format", "da formato", "format(${cursor})"),
            m("replace", "reemplaza texto", "replace(${cursor})"),
            m("lower", "a minúsculas", "lower()"),
            m("upper", "a mayúsculas", "upper()"),
            m("startswith", "empieza con", "startswith(${cursor})"),
            m("endswith", "termina con", "endswith(${cursor})"),
            m("sort", "ordena", "sort()"),
            m("pop", "quita y devuelve", "pop(${cursor})"),
            m("remove", "quita un valor", "remove(${cursor})"));

    private static final List<Miembro> JAVA_MIEMBROS = List.of(
            m("size", "cantidad", "size()"),
            m("length", "largo", "length()"),
            m("isEmpty", "está vacío", "isEmpty()"),
            m("get", "elemento", "get(${cursor})"),
            m("add", "añade", "add(${cursor})"),
            m("put", "añade clave y valor", "put(${cursor})"),
            m("equals", "es igual a", "equals(${cursor})"),
            m("toString", "como texto", "toString()"),
            m("stream", "pasa a stream", "stream()"),
            m("map", "transforma", "map(${elemento} -> ${cursor})"),
            m("filter", "filtra", "filter(${elemento} -> ${cursor})"),
            m("collect", "recoge el resultado", "collect(${cursor})"),
            m("forEach", "recorre", "forEach(${elemento} -> ${cursor})"),
            m("contains", "contiene", "contains(${cursor})"),
            m("println", "escribe una línea", "println(${cursor})"));

    /** Tras un punto: solo métodos. Si ninguno encaja, se vuelve a las palabras de siempre. */
    private static List<Opcion> miembros(String prefijo, String antes, List<Miembro> lista) {
        if (antes.length() < 2 || antes.charAt(antes.length() - 1) != '.') {
            return null;
        }
        char previo = antes.charAt(antes.length() - 2);
        if (!(Character.isLetterOrDigit(previo) || previo == '_' || previo == ')' || previo == ']')
                || Character.isDigit(previo) && !Character.isLetter(antes.charAt(Math.max(0, antes.length() - 3)))) {
            return null;
        }
        String minuscula = prefijo.toLowerCase(Locale.ROOT);
        List<Opcion> salida = new ArrayList<>();
        for (Miembro miembro : lista) {
            if (miembro.nombre().toLowerCase(Locale.ROOT).startsWith(minuscula)
                    && !miembro.nombre().equalsIgnoreCase(prefijo) && salida.size() < MAXIMO) {
                salida.add(new Opcion(miembro.nombre(), miembro.detalle(), miembro.plantilla()));
            }
        }
        return salida.isEmpty() ? null : salida;
    }
}
