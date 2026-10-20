package codice.editor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Abreviaturas de CSS: «m10-20» → «margin: 10px 20px;», «df+aic» → dos declaraciones. */
final class EmmetCss {
    private record Linea(String propiedad, String valor) {
    }

    private static final Map<String, String> PROPIEDADES = new HashMap<>();
    private static final Map<String, String[]> LINEAS = new HashMap<>();
    private static final Map<String, Map<String, String>> VALORES = new HashMap<>();
    private static final Set<String> NOMBRES = new java.util.TreeSet<>();
    private static final Set<String> SIN_UNIDAD = Set.of(
            "line-height", "z-index", "opacity", "font-weight", "flex", "flex-grow", "flex-shrink", "order", "zoom",
            "columns", "orphans", "widows", "tab-size", "aspect-ratio", "scale", "flex-basis-none");
    private static final Set<String> CRUDAS = Set.of(
            "font-family", "content", "background-image", "grid-template-columns", "grid-template-rows",
            "grid-area", "list-style", "will-change", "quotes");

    private static void p(String abreviatura, String propiedad) {
        PROPIEDADES.put(abreviatura, propiedad);
        NOMBRES.add(propiedad);
    }

    private static void l(String abreviatura, String propiedad, String valor) {
        LINEAS.put(abreviatura, new String[] {propiedad, valor});
    }

    private static void v(String propiedad, String... pares) {
        Map<String, String> mapa = new HashMap<>();
        for (int k = 0; k + 1 < pares.length; k += 2) {
            mapa.put(pares[k], pares[k + 1]);
        }
        VALORES.put(propiedad, mapa);
    }

    static {
        p("m", "margin"); p("mt", "margin-top"); p("mr", "margin-right"); p("mb", "margin-bottom");
        p("ml", "margin-left"); p("mx", "margin-inline"); p("my", "margin-block");
        p("p", "padding"); p("pt", "padding-top"); p("pr", "padding-right"); p("pb", "padding-bottom");
        p("pl", "padding-left"); p("px", "padding-inline"); p("py", "padding-block");
        p("w", "width"); p("h", "height"); p("minw", "min-width"); p("maxw", "max-width");
        p("minh", "min-height"); p("maxh", "max-height");
        p("t", "top"); p("r", "right"); p("b", "bottom"); p("l", "left"); p("z", "z-index");
        p("pos", "position"); p("d", "display"); p("fl", "float"); p("cl", "clear");
        p("ov", "overflow"); p("ovx", "overflow-x"); p("ovy", "overflow-y");
        p("c", "color"); p("bg", "background"); p("bgc", "background-color"); p("bgi", "background-image");
        p("bgr", "background-repeat"); p("bgp", "background-position"); p("bgs", "background-size");
        p("bd", "border"); p("bdt", "border-top"); p("bdr", "border-right"); p("bdb", "border-bottom");
        p("bdl", "border-left"); p("bdc", "border-color"); p("bdw", "border-width"); p("bds", "border-style");
        p("bdrs", "border-radius"); p("bxsh", "box-shadow"); p("bxz", "box-sizing"); p("op", "opacity");
        p("fz", "font-size"); p("fw", "font-weight"); p("ff", "font-family"); p("fs", "font-style");
        p("lh", "line-height"); p("ls", "letter-spacing"); p("ta", "text-align"); p("td", "text-decoration");
        p("tt", "text-transform"); p("ti", "text-indent"); p("tsh", "text-shadow"); p("va", "vertical-align");
        p("ws", "white-space"); p("cur", "cursor"); p("gap", "gap"); p("fx", "flex"); p("fxd", "flex-direction");
        p("fxw", "flex-wrap"); p("fxg", "flex-grow"); p("fxs", "flex-shrink"); p("fxb", "flex-basis");
        p("jc", "justify-content"); p("ai", "align-items"); p("as", "align-self"); p("ac", "align-content");
        p("ord", "order"); p("gtc", "grid-template-columns"); p("gtr", "grid-template-rows");
        p("ga", "grid-area"); p("gc", "grid-column"); p("gr", "grid-row"); p("trs", "transition");
        p("trf", "transform"); p("anim", "animation"); p("out", "outline"); p("ct", "content");
        p("v", "visibility"); p("lis", "list-style"); p("pe", "pointer-events"); p("us", "user-select");
        p("fil", "filter"); p("asp", "aspect-ratio"); p("obf", "object-fit"); p("objp", "object-position");
        p("cc", "caret-color"); p("rg", "row-gap"); p("cg", "column-gap");
        for (String extra : new String[] {"appearance", "backdrop-filter", "clip-path", "resize", "scroll-behavior",
                "text-overflow", "word-break", "overflow-wrap", "inset", "isolation", "mix-blend-mode",
                "transition-duration", "transition-property", "animation-name", "animation-duration",
                "border-collapse", "table-layout", "font-variant", "will-change", "perspective", "scale", "rotate"}) {
            NOMBRES.add(extra);
        }

        l("db", "display", "block"); l("dib", "display", "inline-block"); l("di", "display", "inline");
        l("dn", "display", "none"); l("df", "display", "flex"); l("dif", "display", "inline-flex");
        l("dg", "display", "grid"); l("dc", "display", "contents");
        l("posa", "position", "absolute"); l("posr", "position", "relative"); l("posf", "position", "fixed");
        l("poss", "position", "sticky");
        l("aic", "align-items", "center"); l("aifs", "align-items", "flex-start");
        l("aife", "align-items", "flex-end"); l("ais", "align-items", "stretch");
        l("jcc", "justify-content", "center"); l("jcsb", "justify-content", "space-between");
        l("jcsa", "justify-content", "space-around"); l("jcse", "justify-content", "space-evenly");
        l("jcfs", "justify-content", "flex-start"); l("jcfe", "justify-content", "flex-end");
        l("fdc", "flex-direction", "column"); l("fdr", "flex-direction", "row");
        l("fww", "flex-wrap", "wrap"); l("fwnw", "flex-wrap", "nowrap");
        l("tac", "text-align", "center"); l("tal", "text-align", "left"); l("tar", "text-align", "right");
        l("taj", "text-align", "justify");
        l("tdn", "text-decoration", "none"); l("tdu", "text-decoration", "underline");
        l("ttu", "text-transform", "uppercase"); l("ttc", "text-transform", "capitalize");
        l("ttl", "text-transform", "lowercase");
        l("fwb", "font-weight", "bold"); l("fwn", "font-weight", "normal"); l("fsi", "font-style", "italic");
        l("cp", "cursor", "pointer"); l("ovh", "overflow", "hidden"); l("ova", "overflow", "auto");
        l("ovs", "overflow", "scroll"); l("bsbb", "box-sizing", "border-box");
        l("wsnw", "white-space", "nowrap"); l("pen", "pointer-events", "none");
        l("tove", "text-overflow", "ellipsis");

        v("display", "b", "block", "n", "none", "f", "flex", "i", "inline", "ib", "inline-block", "g", "grid",
                "if", "inline-flex", "t", "table");
        v("position", "a", "absolute", "r", "relative", "f", "fixed", "s", "static", "st", "sticky");
        v("float", "l", "left", "r", "right", "n", "none");
        v("text-align", "c", "center", "l", "left", "r", "right", "j", "justify");
        v("font-weight", "b", "bold", "n", "normal");
        v("overflow", "h", "hidden", "a", "auto", "s", "scroll", "v", "visible");
        v("overflow-x", "h", "hidden", "a", "auto", "s", "scroll", "v", "visible");
        v("overflow-y", "h", "hidden", "a", "auto", "s", "scroll", "v", "visible");
        v("cursor", "p", "pointer", "d", "default");
        v("text-decoration", "n", "none", "u", "underline");
        v("flex-direction", "c", "column", "r", "row");
        v("justify-content", "c", "center", "sb", "space-between", "sa", "space-around", "fs", "flex-start",
                "fe", "flex-end");
        v("align-items", "c", "center", "s", "stretch", "fs", "flex-start", "fe", "flex-end");
        v("visibility", "h", "hidden", "v", "visible");
        v("box-sizing", "bb", "border-box", "cb", "content-box");
        v("text-transform", "u", "uppercase", "l", "lowercase", "c", "capitalize");
        v("background-repeat", "n", "no-repeat", "x", "repeat-x", "y", "repeat-y");
        v("background-size", "c", "cover", "ct", "contain");
        v("object-fit", "c", "cover", "ct", "contain");
        v("white-space", "n", "nowrap");
        for (String borde : new String[] {"border", "border-top", "border-right", "border-bottom", "border-left",
                "outline", "border-style"}) {
            v(borde, "s", "solid", "d", "dashed", "dt", "dotted", "n", "none");
        }
    }

    private EmmetCss() {
    }

    static Emmet.Expansion expandir(String abreviatura, String base) {
        List<Linea> lineas = analizar(abreviatura);
        if (lineas == null || lineas.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        List<Emmet.Campo> campos = new ArrayList<>();
        for (int k = 0; k < lineas.size(); k++) {
            if (k > 0) {
                sb.append('\n').append(base == null ? "" : base);
            }
            Linea linea = lineas.get(k);
            sb.append(linea.propiedad()).append(": ");
            if (linea.valor() == null) {
                campos.add(new Emmet.Campo(sb.length(), sb.length()));
            } else {
                sb.append(linea.valor());
            }
            sb.append(';');
        }
        return new Emmet.Expansion(sb.toString(), List.copyOf(campos), sb.length());
    }

    static boolean reconocida(String abreviatura) {
        List<Linea> lineas = analizar(abreviatura);
        return lineas != null && !lineas.isEmpty();
    }

    /** La vista previa solo sale cuando hay algo más que letras sueltas, o una declaración completa como «df». */
    static boolean conOperadores(String abreviatura) {
        if (LINEAS.containsKey(abreviatura)) {
            return true;
        }
        for (int i = 0; i < abreviatura.length(); i++) {
            char c = abreviatura.charAt(i);
            if (Character.isDigit(c) || "-+:#!.".indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static List<Linea> analizar(String abreviatura) {
        if (abreviatura == null || abreviatura.isBlank() || abreviatura.indexOf(' ') >= 0) {
            return null;
        }
        List<Linea> salida = new ArrayList<>();
        for (String parte : partir(abreviatura)) {
            Linea linea = parte(parte);
            if (linea == null) {
                return null;
            }
            salida.add(linea);
        }
        return salida;
    }

    /** Parte por «+» sin romper lo que está entre paréntesis, como en «bgc:rgba(0,0,0,.5)». */
    private static List<String> partir(String s) {
        List<String> partes = new ArrayList<>();
        int profundidad = 0;
        int inicio = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                profundidad++;
            } else if (c == ')') {
                profundidad--;
            } else if (c == '+' && profundidad == 0) {
                partes.add(s.substring(inicio, i));
                inicio = i + 1;
            }
        }
        partes.add(s.substring(inicio));
        return partes;
    }

    private static Linea parte(String texto) {
        String parte = texto;
        boolean importante = parte.endsWith("!") && parte.length() > 1;
        if (importante) {
            parte = parte.substring(0, parte.length() - 1);
        }
        if (parte.isEmpty() || parte.equals("-")) {
            return null;
        }
        String[] fija = LINEAS.get(parte);
        if (fija != null) {
            return new Linea(fija[0], fija[1] + (importante ? " !important" : ""));
        }
        String abreviatura;
        String resto;
        int dosPuntos = parte.indexOf(':');
        if (dosPuntos > 0) {
            abreviatura = parte.substring(0, dosPuntos);
            resto = parte.substring(dosPuntos + 1);
        } else {
            int k = 0;
            while (k < parte.length() && Character.isLetter(parte.charAt(k))) {
                k++;
            }
            abreviatura = parte.substring(0, k);
            resto = parte.substring(k);
        }
        String propiedad = propiedad(abreviatura);
        if (propiedad == null) {
            return null;
        }
        if (resto.isEmpty()) {
            return new Linea(propiedad, importante ? "!important" : null);
        }
        String valor = valor(propiedad, resto);
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return new Linea(propiedad, valor + (importante ? " !important" : ""));
    }

    private static String propiedad(String abreviatura) {
        if (abreviatura.isEmpty()) {
            return null;
        }
        String a = abreviatura.toLowerCase(Locale.ROOT);
        String directa = PROPIEDADES.get(a);
        if (directa != null) {
            return directa;
        }
        if (NOMBRES.contains(a)) {
            return a;
        }
        if (a.length() >= 3 && a.indexOf('-') < 0 || a.indexOf('-') > 0) {
            // Por el comienzo del nombre: «backg» o «font-s». Gana el más corto.
            String mejor = null;
            for (String nombre : NOMBRES) {
                if (nombre.startsWith(a) && (mejor == null || nombre.length() < mejor.length())) {
                    mejor = nombre;
                }
            }
            return mejor;
        }
        return null;
    }

    private static boolean esDigito(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean llevaUnidad(String propiedad) {
        return !SIN_UNIDAD.contains(propiedad);
    }

    private static String valor(String propiedad, String resto) {
        String r = resto.startsWith(":") ? resto.substring(1) : resto;
        if (r.isEmpty() || r.endsWith("-")) {
            return null;
        }
        if (CRUDAS.contains(propiedad)) {
            return r;
        }
        Map<String, String> palabras = VALORES.getOrDefault(propiedad, Map.of());
        StringBuilder salida = new StringBuilder();
        boolean previoEsValor = false;
        int i = 0;
        int n = r.length();
        while (i < n) {
            char c = r.charAt(i);
            if (c == '-') {
                if (previoEsValor) {
                    // Entre dos valores el guion solo separa: «m10-20».
                    i++;
                    previoEsValor = false;
                    continue;
                }
                boolean signo = i + 1 < n && (esDigito(r.charAt(i + 1)) || r.charAt(i + 1) == '.');
                if (!signo) {
                    i++;
                    continue;
                }
            }
            if (salida.length() > 0) {
                salida.append(' ');
            }
            if (c == '#') {
                int j = i + 1;
                while (j < n && Character.digit(r.charAt(j), 16) >= 0) {
                    j++;
                }
                String hex = r.substring(i + 1, j);
                salida.append('#').append(expandirHex(hex));
                i = j;
                previoEsValor = true;
            } else if (esDigito(c) || c == '.' || c == '-') {
                int j = i;
                if (c == '-') {
                    j++;
                }
                while (j < n && (esDigito(r.charAt(j)) || r.charAt(j) == '.')) {
                    j++;
                }
                String numero = r.substring(i, j);
                int u = j;
                while (u < n && (Character.isLetter(r.charAt(u)) || r.charAt(u) == '%')) {
                    u++;
                }
                String unidad = r.substring(j, u);
                salida.append(conUnidad(propiedad, numero, unidad));
                i = u;
                previoEsValor = true;
            } else if (Character.isLetter(c)) {
                int j = i;
                while (j < n && (Character.isLetterOrDigit(r.charAt(j)) || r.charAt(j) == '_'
                        || (r.charAt(j) == '-' && !(j + 1 < n && (esDigito(r.charAt(j + 1)) || r.charAt(j + 1) == '.'
                        || r.charAt(j + 1) == '#'))))) {
                    j++;
                }
                String palabra = r.substring(i, j);
                if (j < n && r.charAt(j) == '(') {
                    int profundidad = 0;
                    int k = j;
                    do {
                        if (r.charAt(k) == '(') {
                            profundidad++;
                        } else if (r.charAt(k) == ')') {
                            profundidad--;
                        }
                        k++;
                    } while (profundidad > 0 && k < n);
                    if (profundidad != 0) {
                        return null;
                    }
                    salida.append(r, i, k);
                    i = k;
                } else {
                    salida.append(palabras.getOrDefault(palabra, generica(palabra)));
                    i = j;
                }
                previoEsValor = true;
            } else {
                salida.append(c);
                i++;
                previoEsValor = false;
            }
        }
        return salida.toString();
    }

    private static String generica(String palabra) {
        return switch (palabra) {
            case "a" -> "auto";
            case "n" -> "none";
            case "i" -> "inherit";
            default -> palabra;
        };
    }

    private static String conUnidad(String propiedad, String numero, String unidad) {
        String u = switch (unidad) {
            case "p" -> "%";
            case "e" -> "em";
            case "r" -> "rem";
            case "x" -> "ex";
            case "" -> llevaUnidad(propiedad) && !esCero(numero) ? "px" : "";
            default -> unidad;
        };
        return numero + u;
    }

    private static boolean esCero(String numero) {
        String limpio = numero.replace("-", "").replace(".", "").replace("0", "");
        return limpio.isEmpty() && !numero.endsWith(".");
    }

    private static String expandirHex(String hex) {
        return switch (hex.length()) {
            case 1 -> hex.repeat(6);
            case 2 -> hex.repeat(3);
            default -> hex;
        };
    }
}
