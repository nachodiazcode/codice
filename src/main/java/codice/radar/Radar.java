package codice.radar;

import codice.editor.IndiceProyecto;
import codice.editor.Lenguaje;
import codice.editor.Simbolos;
import codice.editor.TextoArchivo;
import codice.radar.Regla.Gravedad;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * El Radar de calidad: lee los archivos de código de un proyecto y señala lo que un revisor atento notaría
 * (secretos, errores tragados, funciones enormes, ramas de más…). Todo con reglas simples y explicables; no
 * ejecuta nada ni sale a la red.
 */
public final class Radar {
    /** Un aviso concreto: dónde está y qué lo causó. Nunca incluye el valor de un secreto. */
    public record Hallazgo(Regla regla, Gravedad gravedad, Path ruta, int linea, String detalle) {
    }

    /** Medidas de una función o método. */
    public record Funcion(String nombre, Path ruta, int linea, int longitud, int complejidad, int anidacion) {
        int peso() {
            return longitud + complejidad * 3 + anidacion * 5;
        }
    }

    /** Lo que sale de analizar un solo archivo. */
    public record Archivo(List<Hallazgo> hallazgos, List<Funcion> funciones, int lineas) {
    }

    public static final long MAXIMO_BYTES = 1_000_000;
    public static final int FUNCION_LARGA = 60;
    public static final int FUNCION_MUY_LARGA = 150;
    public static final int COMPLEJIDAD = 15;
    public static final int COMPLEJIDAD_ALTA = 30;
    public static final int ANIDACION = 4;
    public static final int ANIDACION_ALTA = 6;
    public static final int ARCHIVO_GRANDE = 1200;
    public static final int ARCHIVO_ENORME = 3000;
    public static final int LINEA_LARGA = 220;
    private static final int TOPE_POR_REGLA_Y_ARCHIVO = 25;

    private static final Pattern PENDIENTE = Pattern.compile(
            "(?://|#|/\\*|\\*|<!--|--)\\s*(TODO|FIXME|HACK|XXX)\\b[:\\s(-]*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SECRETO_ASIGNADO = Pattern.compile(
            "(?i)\\b([a-z0-9_.-]*(?:api[_-]?key|apikey|secret|passwd|password|token|private[_-]?key)[a-z0-9_.-]*)\\b"
                    + "[\"']?\\s*[:=]\\s*[\"']([^\"'\\s]{8,})[\"']");
    private static final Pattern SECRETO_CONOCIDO = Pattern.compile(
            "AKIA[0-9A-Z]{16}|ghp_[A-Za-z0-9]{30,}|sk-[A-Za-z0-9]{20,}|xox[bpoa]-[A-Za-z0-9-]{10,}"
                    + "|-----BEGIN [A-Z ]*PRIVATE KEY-----");
    private static final Pattern MARCADOR_FALSO = Pattern.compile(
            "(?i)example|ejemplo|your[_-]|tu[_-]|changeme|placeholder|xxxx|\\*{4}|<[^>]+>|\\$\\{|%s|process\\.env|getenv"
                    + "|dummy|sample|test|prueba|secret123|password123|todo");
    private static final Pattern CATCH_VACIO = Pattern.compile("catch\\s*(\\([^)]*\\))?\\s*\\{\\s*\\}");
    private static final Pattern EXCEPT_VACIO = Pattern.compile(
            "except\\b[^:\\n]*:[ \\t]*(?:pass|\\.\\.\\.)[ \\t]*(?:#.*)?$|except\\b[^:\\n]*:[ \\t]*\\n[ \\t]+(?:pass|\\.\\.\\.)[ \\t]*(?:#.*)?$",
            Pattern.MULTILINE);
    private static final Pattern DEPURACION_JS = Pattern.compile("\\bconsole\\.(log|debug|trace)\\s*\\(|\\bdebugger\\b");
    private static final Pattern DEPURACION_JAVA = Pattern.compile("System\\.(out|err)\\.print|\\.printStackTrace\\(\\)");
    private static final Pattern DEPURACION_PY = Pattern.compile("^\\s*print\\s*\\(|\\bbreakpoint\\(\\)|\\bpdb\\.set_trace");
    private static final Pattern DEPURACION_PHP = Pattern.compile("\\b(var_dump|print_r|dd|dump)\\s*\\(");
    private static final Pattern IGUAL_FLOJO = Pattern.compile(
            "(?<![=!<>])==(?!=)(?!\\s*null\\b)|(?<![=!<>])!=(?!=)(?!\\s*null\\b)");
    private static final Pattern VAR_ANTIGUO = Pattern.compile("^\\s*var\\s+[A-Za-z_$]");
    private static final Pattern RAMAS = Pattern.compile("\\b(if|for|while|case|catch|elif|except|foreach)\\b|&&|\\|\\||\\?(?![.?])");

    private Radar() {
    }

    // ---------------------------------------------------------------- un archivo

    public static Archivo analizar(Path ruta, String texto, Lenguaje lenguaje) {
        List<Hallazgo> hallazgos = new ArrayList<>();
        List<Funcion> funciones = new ArrayList<>();
        if (texto == null || texto.isEmpty() || lenguaje == null) {
            return new Archivo(hallazgos, funciones, 0);
        }
        String[] lineas = texto.split("\n", -1);
        boolean minificado = esMinificado(lineas);
        boolean prueba = esDePrueba(ruta);
        boolean codigo = esCodigo(lenguaje);
        if (!minificado) {
            pendientes(ruta, lineas, hallazgos);
        }
        if (lenguaje != Lenguaje.ENTORNO && !minificado) {
            secretos(ruta, lineas, hallazgos);
        }
        if (codigo && !minificado) {
            String limpio = limpiar(texto, lenguaje);
            String[] limpias = limpio.split("\n", -1);
            tragados(ruta, texto, limpio, lenguaje, hallazgos);
            if (!prueba) {
                depuracion(ruta, limpias, lenguaje, hallazgos);
            }
            if (esJs(lenguaje)) {
                javascript(ruta, limpias, hallazgos);
            }
            lineasLargas(ruta, lineas, hallazgos);
            funciones.addAll(medirFunciones(ruta, texto, limpio, lenguaje));
            for (Funcion f : funciones) {
                reglasDeFuncion(f, hallazgos);
            }
            if (lineas.length >= ARCHIVO_GRANDE) {
                Gravedad g = lineas.length >= ARCHIVO_ENORME ? Gravedad.ALERTA : Gravedad.AVISO;
                hallazgos.add(new Hallazgo(Regla.ARCHIVO_GRANDE, g, ruta, 1, lineas.length + " líneas"));
            }
        }
        hallazgos.sort(Comparator.comparingInt(Hallazgo::linea));
        return new Archivo(topar(hallazgos), funciones, lineas.length);
    }

    private static List<Hallazgo> topar(List<Hallazgo> todos) {
        Map<Regla, Integer> cuenta = new EnumMap<>(Regla.class);
        List<Hallazgo> salida = new ArrayList<>();
        for (Hallazgo h : todos) {
            if (cuenta.merge(h.regla(), 1, Integer::sum) <= TOPE_POR_REGLA_Y_ARCHIVO) {
                salida.add(h);
            }
        }
        return salida;
    }

    static boolean esCodigo(Lenguaje l) {
        return esJs(l) || l == Lenguaje.JAVA || l == Lenguaje.PYTHON || l == Lenguaje.PHP;
    }

    private static boolean esJs(Lenguaje l) {
        return l == Lenguaje.JAVASCRIPT || l == Lenguaje.TYPESCRIPT || l == Lenguaje.JSX || l == Lenguaje.TSX;
    }

    static boolean esDePrueba(Path ruta) {
        if (ruta == null) {
            return false;
        }
        String p = ruta.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        return p.contains("/test/") || p.contains("/tests/") || p.contains("/__tests__/") || p.contains(".test.")
                || p.contains(".spec.") || p.contains("/spec/") || p.contains("/fixtures/");
    }

    private static boolean esMinificado(String[] lineas) {
        for (String l : lineas) {
            if (l.length() > 5000) {
                return true;
            }
        }
        return false;
    }

    private static void pendientes(Path ruta, String[] lineas, List<Hallazgo> salida) {
        for (int i = 0; i < lineas.length; i++) {
            String l = lineas[i];
            if (l.length() > 600) {
                continue;
            }
            Matcher m = PENDIENTE.matcher(l);
            if (m.find()) {
                String clave = m.group(1).toUpperCase(Locale.ROOT);
                Gravedad g = clave.equals("TODO") ? Gravedad.INFO : Gravedad.AVISO;
                String nota = m.group(2).strip();
                salida.add(new Hallazgo(Regla.PENDIENTE, g, ruta, i + 1,
                        clave + (nota.isEmpty() ? "" : ": " + recortar(nota, 90))));
            }
        }
    }

    private static void secretos(Path ruta, String[] lineas, List<Hallazgo> salida) {
        String nombre = ruta == null || ruta.getFileName() == null ? "" : ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        if (nombre.endsWith(".example") || nombre.endsWith(".sample") || nombre.endsWith(".lock")
                || nombre.contains("package-lock")) {
            return;
        }
        for (int i = 0; i < lineas.length; i++) {
            String l = lineas[i];
            if (l.length() > 600) {
                continue;
            }
            Matcher m = SECRETO_ASIGNADO.matcher(l);
            if (m.find() && pareceSecreto(m.group(2))) {
                salida.add(new Hallazgo(Regla.SECRETO, Gravedad.ALERTA, ruta, i + 1, m.group(1) + " = «••••»"));
                continue;
            }
            if (SECRETO_CONOCIDO.matcher(l).find()) {
                salida.add(new Hallazgo(Regla.SECRETO, Gravedad.ALERTA, ruta, i + 1, "clave con formato conocido «••••»"));
            }
        }
    }

    /**
     * Una clave de verdad mezcla letras y dígitos; «RESERVED_WORD», una ruta o una dirección no lo son.
     * Se prefiere perder alguna contraseña de palabras sueltas que llenar el informe de falsas alarmas.
     */
    static boolean pareceSecreto(String valor) {
        if (MARCADOR_FALSO.matcher(valor).find() || valor.startsWith("http") || valor.startsWith("/")
                || valor.startsWith("./") || valor.startsWith("~")) {
            return false;
        }
        if (valor.matches("[A-Z][A-Z0-9]*(_[A-Z0-9]+)+") || valor.matches("[a-z][a-z0-9]*(_[a-z0-9]+)+")) {
            return false;
        }
        boolean digito = valor.chars().anyMatch(Character::isDigit);
        boolean letra = valor.chars().anyMatch(Character::isLetter);
        return digito && letra;
    }

    private static void tragados(Path ruta, String original, String limpio, Lenguaje lenguaje, List<Hallazgo> salida) {
        Pattern patron = lenguaje == Lenguaje.PYTHON ? EXCEPT_VACIO : CATCH_VACIO;
        Matcher m = patron.matcher(limpio);
        while (m.find()) {
            // Un comentario dentro del bloque explica por qué se ignora el error: eso es una decisión, no un descuido.
            String bloque = original.substring(m.start(), m.end());
            if (bloque.contains("//") || bloque.contains("/*") || bloque.contains("#")) {
                continue;
            }
            salida.add(new Hallazgo(Regla.CATCH_VACIO, Gravedad.AVISO, ruta, lineaDe(limpio, m.start()),
                    lenguaje == Lenguaje.PYTHON ? "except sin hacer nada" : "catch vacío"));
        }
    }

    private static void depuracion(Path ruta, String[] limpias, Lenguaje lenguaje, List<Hallazgo> salida) {
        Pattern patron = switch (lenguaje) {
            case JAVA -> DEPURACION_JAVA;
            case PYTHON -> DEPURACION_PY;
            case PHP -> DEPURACION_PHP;
            default -> DEPURACION_JS;
        };
        for (int i = 0; i < limpias.length; i++) {
            Matcher m = patron.matcher(limpias[i]);
            if (m.find()) {
                salida.add(new Hallazgo(Regla.DEPURACION, Gravedad.INFO, ruta, i + 1, m.group().strip()));
            }
        }
    }

    private static void javascript(Path ruta, String[] limpias, List<Hallazgo> salida) {
        for (int i = 0; i < limpias.length; i++) {
            String l = limpias[i];
            if (VAR_ANTIGUO.matcher(l).find()) {
                salida.add(new Hallazgo(Regla.VAR_ANTIGUO, Gravedad.INFO, ruta, i + 1, "var"));
            }
            if (IGUAL_FLOJO.matcher(l).find()) {
                salida.add(new Hallazgo(Regla.IGUALDAD_FLOJA, Gravedad.INFO, ruta, i + 1, recortar(l.strip(), 80)));
            }
        }
    }

    private static void lineasLargas(Path ruta, String[] lineas, List<Hallazgo> salida) {
        for (int i = 0; i < lineas.length; i++) {
            if (lineas[i].length() > LINEA_LARGA && lineas[i].length() <= 5000) {
                salida.add(new Hallazgo(Regla.LINEA_LARGA, Gravedad.INFO, ruta, i + 1, lineas[i].length() + " caracteres"));
            }
        }
    }

    private static void reglasDeFuncion(Funcion f, List<Hallazgo> salida) {
        if (f.longitud() > FUNCION_LARGA) {
            salida.add(new Hallazgo(Regla.FUNCION_LARGA,
                    f.longitud() > FUNCION_MUY_LARGA ? Gravedad.ALERTA : Gravedad.AVISO, f.ruta(), f.linea(),
                    f.nombre() + ": " + f.longitud() + " líneas"));
        }
        if (f.complejidad() > COMPLEJIDAD) {
            salida.add(new Hallazgo(Regla.COMPLEJIDAD,
                    f.complejidad() > COMPLEJIDAD_ALTA ? Gravedad.ALERTA : Gravedad.AVISO, f.ruta(), f.linea(),
                    f.nombre() + ": complejidad " + f.complejidad()));
        }
        if (f.anidacion() > ANIDACION) {
            salida.add(new Hallazgo(Regla.ANIDACION,
                    f.anidacion() > ANIDACION_ALTA ? Gravedad.ALERTA : Gravedad.AVISO, f.ruta(), f.linea(),
                    f.nombre() + ": " + f.anidacion() + " niveles"));
        }
    }

    // ---------------------------------------------------------------- limpiar texto y medir funciones

    /**
     * Copia del texto donde los comentarios y el contenido de las cadenas son espacios, con los mismos
     * saltos de línea: así las llaves y palabras que cuentan son solo las del código.
     */
    static String limpiar(String texto, Lenguaje lenguaje) {
        char[] c = texto.toCharArray();
        boolean hash = lenguaje == Lenguaje.PYTHON || lenguaje == Lenguaje.PHP;
        boolean barras = lenguaje != Lenguaje.PYTHON;
        boolean acento = esJs(lenguaje);
        int i = 0;
        while (i < c.length) {
            char x = c[i];
            if (barras && x == '/' && i + 1 < c.length && c[i + 1] == '/' || hash && x == '#') {
                while (i < c.length && c[i] != '\n') {
                    c[i++] = ' ';
                }
            } else if (barras && x == '/' && i + 1 < c.length && c[i + 1] == '*') {
                c[i++] = ' ';
                c[i++] = ' ';
                while (i < c.length && !(c[i] == '*' && i + 1 < c.length && c[i + 1] == '/')) {
                    if (c[i] != '\n') {
                        c[i] = ' ';
                    }
                    i++;
                }
                if (i < c.length) {
                    c[i++] = ' ';
                }
                if (i < c.length) {
                    c[i++] = ' ';
                }
            } else if (x == '"' || x == '\'' || (acento && x == '`')) {
                boolean triple = lenguaje == Lenguaje.PYTHON && i + 2 < c.length && c[i + 1] == x && c[i + 2] == x;
                int largoApertura = triple ? 3 : 1;
                i += largoApertura;
                while (i < c.length) {
                    if (c[i] == '\\' && i + 1 < c.length) {
                        c[i++] = ' ';
                        if (c[i] != '\n') {
                            c[i] = ' ';
                        }
                        i++;
                        continue;
                    }
                    if (triple ? (i + 2 < c.length && c[i] == x && c[i + 1] == x && c[i + 2] == x)
                            : (c[i] == x || (c[i] == '\n' && x != '`'))) {
                        i += triple ? 3 : (c[i] == '\n' ? 0 : 1);
                        break;
                    }
                    if (c[i] != '\n') {
                        c[i] = ' ';
                    }
                    i++;
                }
            } else {
                i++;
            }
        }
        return new String(c);
    }

    private static int lineaDe(String texto, int desplazamiento) {
        int linea = 1;
        for (int i = 0; i < desplazamiento && i < texto.length(); i++) {
            if (texto.charAt(i) == '\n') {
                linea++;
            }
        }
        return linea;
    }

    private static List<Funcion> medirFunciones(Path ruta, String original, String limpio, Lenguaje lenguaje) {
        List<Simbolos.Simbolo> simbolos = Simbolos.extraer(original, lenguaje);
        List<Funcion> funciones = new ArrayList<>();
        int[] inicios = iniciosDeLinea(limpio);
        String[] lineas = limpio.split("\n", -1);
        for (Simbolos.Simbolo s : simbolos) {
            if (!(s.tipo().equals("función") || s.tipo().equals("método") || s.tipo().equals("constructor"))) {
                continue;
            }
            Funcion f = lenguaje == Lenguaje.PYTHON ? medirPython(ruta, s, lineas)
                    : medirLlaves(ruta, s, limpio, inicios);
            if (f != null) {
                funciones.add(f);
            }
        }
        return funciones;
    }

    private static int[] iniciosDeLinea(String texto) {
        List<Integer> inicios = new ArrayList<>();
        inicios.add(0);
        for (int i = 0; i < texto.length(); i++) {
            if (texto.charAt(i) == '\n') {
                inicios.add(i + 1);
            }
        }
        return inicios.stream().mapToInt(Integer::intValue).toArray();
    }

    private static Funcion medirLlaves(Path ruta, Simbolos.Simbolo s, String limpio, int[] inicios) {
        if (s.linea() >= inicios.length) {
            return null;
        }
        int i = inicios[s.linea()];
        int parentesis = 0;
        int abre = -1;
        while (i < limpio.length() && i < inicios[s.linea()] + 1500) {
            char c = limpio.charAt(i);
            if (c == '(') {
                parentesis++;
            } else if (c == ')') {
                parentesis--;
            } else if (parentesis <= 0 && c == ';') {
                return null;
            } else if (parentesis <= 0 && c == '{') {
                abre = i;
                break;
            }
            i++;
        }
        if (abre < 0) {
            return null;
        }
        int profundidad = 0;
        int maxima = 0;
        int fin = -1;
        for (int k = abre; k < limpio.length(); k++) {
            char c = limpio.charAt(k);
            if (c == '{') {
                profundidad++;
                maxima = Math.max(maxima, profundidad);
            } else if (c == '}') {
                profundidad--;
                if (profundidad == 0) {
                    fin = k;
                    break;
                }
            }
        }
        if (fin < 0) {
            return null;
        }
        int lineaFin = lineaDe(limpio, fin);
        String cuerpo = limpio.substring(abre, fin);
        return new Funcion(s.nombre(), ruta, s.linea() + 1, lineaFin - s.linea(), 1 + contarRamas(cuerpo),
                Math.max(0, maxima - 1));
    }

    private static Funcion medirPython(Path ruta, Simbolos.Simbolo s, String[] lineas) {
        if (s.linea() >= lineas.length) {
            return null;
        }
        int sangria = sangria(lineas[s.linea()]);
        int ultima = s.linea();
        int maxima = 0;
        StringBuilder cuerpo = new StringBuilder();
        for (int i = s.linea() + 1; i < lineas.length; i++) {
            if (lineas[i].isBlank()) {
                continue;
            }
            int actual = sangria(lineas[i]);
            if (actual <= sangria) {
                break;
            }
            ultima = i;
            maxima = Math.max(maxima, (actual - sangria) / 4);
            cuerpo.append(lineas[i]).append('\n');
        }
        if (ultima == s.linea()) {
            return null;
        }
        return new Funcion(s.nombre(), ruta, s.linea() + 1, ultima - s.linea() + 1,
                1 + contarRamas(cuerpo.toString()), Math.max(0, maxima - 1));
    }

    private static int sangria(String linea) {
        int n = 0;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (c == ' ') {
                n++;
            } else if (c == '\t') {
                n += 4;
            } else {
                break;
            }
        }
        return n;
    }

    private static int contarRamas(String cuerpo) {
        Matcher m = RAMAS.matcher(cuerpo);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    private static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }

    // ---------------------------------------------------------------- todo el proyecto

    /** Los hallazgos de todo el proyecto y sus números; {@code progreso} recibe el porcentaje (0-100). */
    public static Informe analizarProyecto(Path raiz, List<Path> archivos, IntConsumer progreso,
                                           BooleanSupplier cancelado) {
        long inicio = System.nanoTime();
        List<Hallazgo> hallazgos = new ArrayList<>();
        List<Funcion> funciones = new ArrayList<>();
        long lineas = 0;
        int leidos = 0;
        int total = Math.max(1, archivos.size());
        for (int k = 0; k < archivos.size(); k++) {
            if (cancelado != null && cancelado.getAsBoolean()) {
                break;
            }
            Path ruta = archivos.get(k);
            if (progreso != null && k % 20 == 0) {
                progreso.accept(100 * k / total);
            }
            Lenguaje lenguaje = Lenguaje.porNombre(ruta.getFileName().toString());
            if (IndiceProyecto.omitirEnPaleta(ruta) || IndiceProyecto.esBinarioPorNombre(ruta)
                    || lenguaje == Lenguaje.JSON && ruta.toString().endsWith("package-lock.json")) {
                continue;
            }
            try {
                if (Files.size(ruta) > MAXIMO_BYTES) {
                    continue;
                }
                TextoArchivo leido = TextoArchivo.leer(Files.readAllBytes(ruta));
                if (leido.binario) {
                    continue;
                }
                Archivo resultado = analizar(ruta, leido.texto, lenguaje);
                hallazgos.addAll(resultado.hallazgos());
                funciones.addAll(resultado.funciones());
                lineas += resultado.lineas();
                leidos++;
            } catch (IOException | RuntimeException e) {
                // Un archivo ilegible no detiene el análisis del resto.
            }
        }
        if (progreso != null) {
            progreso.accept(100);
        }
        funciones.sort(Comparator.comparingInt(Funcion::peso).reversed());
        List<Funcion> peores = funciones.size() > 15 ? new ArrayList<>(funciones.subList(0, 15)) : funciones;
        long ms = (System.nanoTime() - inicio) / 1_000_000;
        return new Informe(raiz, List.copyOf(hallazgos), leidos, lineas, ms, List.copyOf(peores), funciones.size());
    }
}
