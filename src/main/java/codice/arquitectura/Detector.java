package codice.arquitectura;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee el proyecto y reconoce patrones de diseño, anti-patrones y el estilo de arquitectura. Son
 * heurísticas sobre el texto (sin compilar): rápidas, locales y explicables, pensadas para aprender y
 * conversar sobre el diseño, no para dictar sentencia. Las pruebas del proyecto no se cuentan.
 */
public final class Detector {
    private Detector() {
    }

    /** Dónde se vio un patrón y por qué se cree que está ahí. */
    public record Hallazgo(Patron patron, Path ruta, int linea, String tipo, String senal) {
    }

    /** La forma general del proyecto. */
    public record Estilo(String nombre, String explicacion, List<String> senales) {
    }

    public record Informe(List<Hallazgo> hallazgos, Estilo estilo, int archivos, int tipos) {
        public Informe {
            hallazgos = List.copyOf(hallazgos);
        }

        /** Hallazgos agrupados por patrón, en el orden del catálogo. */
        public Map<Patron, List<Hallazgo>> porPatron() {
            Map<Patron, List<Hallazgo>> salida = new EnumMap<>(Patron.class);
            for (Hallazgo h : hallazgos) {
                salida.computeIfAbsent(h.patron(), k -> new ArrayList<>()).add(h);
            }
            return salida;
        }

        /** El informe en Markdown, para pegarlo en un README, un PR o la wiki del equipo. */
        public String aMarkdown(Path raiz) {
            StringBuilder b = new StringBuilder("# Arquitectura del proyecto\n\n");
            b.append("**Estilo:** ").append(estilo.nombre()).append(". ").append(estilo.explicacion()).append("\n\n");
            b.append(archivos).append(" archivos y ").append(tipos).append(" tipos analizados (sin pruebas).\n");
            for (Map.Entry<Patron, List<Hallazgo>> e : porPatron().entrySet()) {
                Patron p = e.getKey();
                b.append("\n## ").append(p.antipatron() ? "⚠ " : "").append(p.nombre).append(" (")
                        .append(e.getValue().size()).append(")\n\n").append(p.que).append("\n\n");
                for (Hallazgo h : e.getValue().stream().limit(15).toList()) {
                    String ruta = raiz != null && h.ruta().startsWith(raiz) ? raiz.relativize(h.ruta()).toString()
                            : h.ruta().toString();
                    b.append("- `").append(h.tipo()).append("` — ").append(ruta.replace('\\', '/')).append(':')
                            .append(h.linea()).append(" — ").append(h.senal()).append('\n');
                }
                if (e.getValue().size() > 15) {
                    b.append("- …y ").append(e.getValue().size() - 15).append(" más\n");
                }
            }
            return b.append("\n_Generado por Códice._\n").toString();
        }
    }

    private static final Set<String> EXTENSIONES = Set.of("java", "kt", "cs", "ts", "tsx", "js", "jsx", "mjs", "py");
    private static final int MAX_ARCHIVOS = 4000;
    private static final long MAX_BYTES = 400_000;

    // ---------------------------------------------------------------- entrada

    /** Lee los archivos de código (sin pruebas) y los analiza. */
    public static Informe analizar(List<Path> archivos, Path raiz) {
        Map<Path, String> textos = new LinkedHashMap<>();
        for (Path p : archivos) {
            if (textos.size() >= MAX_ARCHIVOS) {
                break;
            }
            if (!esCodigo(p) || esPrueba(relativa(raiz, p))) {
                continue;
            }
            try {
                if (Files.isRegularFile(p) && Files.size(p) <= MAX_BYTES) {
                    textos.put(p, Files.readString(p, StandardCharsets.UTF_8));
                }
            } catch (IOException | java.io.UncheckedIOException e) {
                // Ilegible o no es UTF-8: se salta.
            }
        }
        return analizarTextos(textos, raiz);
    }

    /** El análisis sobre textos ya leídos (así se prueba sin disco). */
    public static Informe analizarTextos(Map<Path, String> textos, Path raiz) {
        List<Fuente> fuentes = new ArrayList<>();
        List<Tipo> tipos = new ArrayList<>();
        for (Map.Entry<Path, String> e : textos.entrySet()) {
            if (!esCodigo(e.getKey()) || esPrueba(relativa(raiz, e.getKey()))) {
                continue;
            }
            Fuente f = new Fuente(e.getKey(), e.getValue());
            fuentes.add(f);
            tipos.addAll(f.tipos());
        }
        List<Hallazgo> hallazgos = new ArrayList<>();
        Map<String, List<Tipo>> implementaciones = new HashMap<>();
        Set<String> abstracciones = new HashSet<>();
        for (Tipo t : tipos) {
            if (t.clase.equals("interface") || t.abstracto) {
                abstracciones.add(t.nombre);
            }
            if (!t.clase.equals("interface")) {
                for (String padre : t.padres) {
                    implementaciones.computeIfAbsent(padre, k -> new ArrayList<>()).add(t);
                }
            }
        }
        for (Tipo t : tipos) {
            porTipo(t, abstracciones, hallazgos);
        }
        estrategias(tipos, implementaciones, hallazgos);
        duplicados(fuentes, hallazgos);
        hallazgos.sort(Comparator.comparing((Hallazgo h) -> h.patron().ordinal())
                .thenComparing(h -> h.ruta().toString()).thenComparingInt(Hallazgo::linea));
        return new Informe(hallazgos, estilo(textos.keySet(), raiz), fuentes.size(), tipos.size());
    }

    // ---------------------------------------------------------------- reglas por tipo

    private static final Pattern RETURN_THIS = Pattern.compile("\\breturn\\s+this\\s*;?");
    private static final Pattern BUILD = Pattern.compile("\\b(build|construir)\\s*\\(");
    private static final String COLECCION_OYENTES =
            "(?:oyentes|listeners|observers|observadores|suscriptores|subscribers|handlers|callbacks)";
    private static final Pattern NOTIFICA = Pattern.compile(
            "for\\s*\\([^)]*:\\s*[\\w.()]*\\b" + COLECCION_OYENTES + "\\b"
                    + "|\\b" + COLECCION_OYENTES + "\\b[\\w.()]*\\.forEach\\s*\\("
                    + "|for\\s+\\w+\\s+in\\s+self\\._?" + COLECCION_OYENTES + "\\b"
                    + "|for\\s*\\((?:const|let|var)\\s+\\w+\\s+of\\s+this\\.#?_?" + COLECCION_OYENTES + "\\b");
    private static final Pattern EXTERNO = Pattern.compile("\\b(ProcessBuilder|HttpClient|HttpURLConnection|"
            + "Runtime\\.getRuntime|DriverManager|subprocess\\.|requests\\.|axios|child_process|execSync|"
            + "WebClient|RestTemplate|SqlConnection)\\b|\\bfetch\\s*\\(");
    private static final Pattern ALMACENAMIENTO = Pattern.compile(
            "(?i)\\bFiles\\.|jdbc|\\bStatement\\b|\\bSELECT\\s|\\bINSERT\\s|\\bfs\\.|\\bjson\\b|sqlite|\\bopen\\(");
    private static final Set<String> COMUNES = Set.of("Runnable", "Serializable", "Comparable", "Cloneable",
            "AutoCloseable", "Closeable", "Iterable", "Object", "Exception", "RuntimeException", "Thread",
            "JPanel", "JComponent", "JFrame", "JDialog", "AbstractAction", "MouseAdapter", "KeyAdapter",
            "Record", "Enum", "Error", "Component", "React");

    private static void porTipo(Tipo t, Set<String> abstracciones, List<Hallazgo> salida) {
        String n = Pattern.quote(t.nombre);
        String b = t.cuerpo;
        List<Metodo> metodos = t.metodos();

        // Singleton
        boolean singleton = false;
        if (t.clase.equals("object")) {
            singleton = true;
            agregar(salida, Patron.SINGLETON, t, t.linea, "declarado como object: una sola instancia");
        } else if (t.python) {
            if (b.contains("__new__") && b.matches("(?s).*\\b_+instanc[ei]a?\\w*\\b.*")) {
                singleton = true;
                agregar(salida, Patron.SINGLETON, t, t.linea, "__new__ devuelve siempre la misma instancia");
            }
        } else {
            boolean privado = Pattern.compile("\\bprivate\\s+" + n + "\\s*\\(|\\bprivate\\s+constructor\\s*\\(")
                    .matcher(b).find();
            Matcher estatico = Pattern.compile("\\bstatic\\s+(?:final\\s+|readonly\\s+|volatile\\s+)*" + n
                    + "\\s+(\\w+)\\s*[=;]|\\bstatic\\s+(?:readonly\\s+)?#?(\\w+)\\s*:\\s*" + n + "\\b").matcher(b);
            if (privado && estatico.find()) {
                singleton = true;
                String nombre = estatico.group(1) != null ? estatico.group(1) : estatico.group(2);
                agregar(salida, Patron.SINGLETON, t, t.linea,
                        "constructor privado y una instancia estática (" + nombre + ")");
            }
        }

        // Fábrica estática
        if (!singleton && !t.python) {
            Matcher m = Pattern.compile("\\bstatic\\s+(?:final\\s+|synchronized\\s+|public\\s+)*(?:<[^>]*>\\s*)?"
                    + n + "(?:<[^>]*>)?\\s+(\\w+)\\s*\\(|\\bstatic\\s+(?:async\\s+)?(\\w+)\\s*\\([^)]*\\)\\s*:\\s*"
                    + n + "\\b").matcher(b);
            Set<String> creadores = new LinkedHashSet<>();
            while (m.find()) {
                String nombre = m.group(1) != null ? m.group(1) : m.group(2);
                if (!nombre.matches("(?i)getInstance|instance|unico|instancia|get|valueOf|values")) {
                    creadores.add(nombre);
                }
            }
            if (!creadores.isEmpty() || t.nombre.matches(".*(Factory|Fabrica)")) {
                agregar(salida, Patron.FABRICA, t, t.linea, creadores.isEmpty() ? "su nombre lo dice"
                        : t.nombre + "." + String.join("(…), " + t.nombre + ".", limitar(creadores, 3)) + "(…)");
            }
        }

        // Builder
        int encadenados = contar(RETURN_THIS, b);
        if (t.nombre.endsWith("Builder") || encadenados >= 2 && BUILD.matcher(b).find()) {
            agregar(salida, Patron.BUILDER, t, t.linea, encadenados >= 2
                    ? encadenados + " métodos devuelven this y hay un build()" : "su nombre lo dice");
        }

        // Observer
        Matcher notifica = NOTIFICA.matcher(b);
        if (notifica.find()) {
            agregar(salida, Patron.OBSERVADOR, t, t.lineaDe(notifica.start()),
                    "recorre una lista de oyentes para avisarles");
        }

        // Command
        if (t.nombre.matches(".*(Command|Comando|Orden|Accion|Action)") && !t.nombre.equals("Accion")
                || t.clase.equals("interface") && metodos.size() == 1 && metodos.get(0).nombre
                .matches("(?i)ejecutar|execute|run|undo|deshacer|hacer|aplicar|handle|invoke|call")) {
            agregar(salida, Patron.COMANDO, t, t.linea, t.clase.equals("interface") && metodos.size() == 1
                    ? "interfaz de una sola acción: " + metodos.get(0).nombre + "()" : "una acción hecha objeto");
        }

        // Template Method
        if (t.abstracto && !t.clase.equals("interface")) {
            Matcher m = Pattern.compile("\\babstract\\s+(?:[\\w<>\\[\\],.?]+\\s+)+?(\\w+)\\s*\\(").matcher(b);
            while (m.find()) {
                String abstracto = m.group(1);
                if (contar(Pattern.compile("\\b" + Pattern.quote(abstracto) + "\\s*\\("), b) >= 2) {
                    agregar(salida, Patron.PLANTILLA, t, t.linea,
                            "un método propio llama al paso abstracto " + abstracto + "()");
                    break;
                }
            }
        }

        // Decorador
        for (String padre : t.padres) {
            if (COMUNES.contains(padre) || padre.equals(t.nombre)) {
                continue;
            }
            String p = Pattern.quote(padre);
            boolean campo = Pattern.compile("\\b(?:private|protected|final|readonly|val)\\s+(?:final\\s+|readonly\\s+)?"
                    + "(?:" + p + "\\s+\\w+|\\w+\\s*:\\s*" + p + "\\b)").matcher(b).find();
            boolean recibe = t.parametrosConstructor().stream().anyMatch(par -> par.matches("(?s).*\\b" + p + "\\b.*"));
            if (campo && recibe) {
                agregar(salida, Patron.DECORADOR, t, t.linea, "es un " + padre + " y envuelve a otro " + padre);
                break;
            }
        }

        // Adaptador
        if (t.nombre.matches(".*(Adapter|Adaptador)") && !t.padres.contains("MouseAdapter")) {
            agregar(salida, Patron.ADAPTADOR, t, t.linea, "su nombre lo dice");
        }

        // Fachada
        Matcher externo = EXTERNO.matcher(b);
        long publicos = metodos.stream().filter(x -> x.publico).count();
        if (!t.clase.equals("interface") && (t.nombre.matches(".*(Facade|Fachada)")
                || publicos >= 5 && externo.find())) {
            String que = externo.find(0) ? externo.group().replace("(", "").strip() : "un sistema externo";
            agregar(salida, Patron.FACHADA, t, t.linea, publicos + " métodos simples sobre " + que);
        }

        // Repositorio
        Set<String> nombres = new HashSet<>();
        metodos.forEach(x -> nombres.add(x.nombre.toLowerCase(Locale.ROOT)));
        boolean guarda = nombres.stream().anyMatch(x -> x.matches("guardar\\w*|save\\w*|persist\\w*|insert\\w*|store"));
        boolean carga = nombres.stream().anyMatch(x -> x.matches("cargar\\w*|load\\w*|find\\w*|buscar\\w*|leer\\w*|get\\w*by\\w*"));
        if (t.nombre.matches(".*(Repository|Repositorio|Dao|DAO|Store)")
                || guarda && carga && ALMACENAMIENTO.matcher(b).find() && !t.clase.equals("interface")) {
            agregar(salida, Patron.REPOSITORIO, t, t.linea, "guarda y carga datos escondiendo dónde viven");
        }

        // Objeto valor
        if (t.clase.equals("record") || t.modificadores.contains("data") || t.dataclass) {
            agregar(salida, Patron.VALOR, t, t.linea,
                    t.clase.equals("record") ? "record inmutable" : t.dataclass ? "@dataclass" : "data class");
        }

        // Inyección de dependencias
        Set<String> recibidas = new LinkedHashSet<>();
        for (String par : t.parametrosConstructor()) {
            Matcher m = Pattern.compile("\\b([A-Z]\\w*)\\b").matcher(par);
            while (m.find()) {
                if (abstracciones.contains(m.group(1)) && !m.group(1).equals(t.nombre)) {
                    recibidas.add(m.group(1));
                }
            }
        }
        if (!recibidas.isEmpty()) {
            agregar(salida, Patron.INYECCION, t, t.linea,
                    "recibe por el constructor " + String.join(", ", limitar(recibidas, 3)));
        }

        // Anti-patrones
        if (!t.anidado && (t.lineas >= 1000 || metodos.size() >= 60)) {
            agregar(salida, Patron.OBJETO_DIOS, t, t.linea, String.format(Locale.ROOT, "%,d líneas y %d métodos",
                    t.lineas, metodos.size()).replace(',', '.'));
        }
        int largos = 0;
        for (Metodo x : metodos) {
            if (x.parametros >= 7 && !x.sobrescribe && largos < 3) {
                largos++;
                agregar(salida, Patron.PARAMETROS, t, x.linea, x.nombre + "(…) recibe " + x.parametros + " parámetros");
            }
        }
        Pattern pregunta = Pattern.compile("\\binstanceof\\b|\\bisinstance\\s*\\(");
        for (Metodo x : metodos) {
            int preguntas = contar(pregunta, x.cuerpo);
            if (preguntas >= 4) {
                agregar(salida, Patron.TIPOS_A_MANO, t, x.linea, x.nombre + "() pregunta " + preguntas
                        + " veces el tipo de un objeto");
                break;
            }
        }
    }

    /** Una interfaz o clase abstracta con dos o más implementaciones intercambiables. */
    private static void estrategias(List<Tipo> tipos, Map<String, List<Tipo>> implementaciones,
                                    List<Hallazgo> salida) {
        Set<String> vistos = new HashSet<>();
        for (Tipo t : tipos) {
            if (!(t.clase.equals("interface") || t.abstracto) || !vistos.add(t.nombre)) {
                continue;
            }
            if (t.nombre.matches(".*(Listener|Oyente|Observer|Exception|Callback|Host|Anfitrion)")) {
                continue;
            }
            List<Tipo> hijas = implementaciones.getOrDefault(t.nombre, List.of());
            Set<String> nombres = new LinkedHashSet<>();
            hijas.forEach(h -> nombres.add(h.nombre));
            if (nombres.size() >= 2) {
                agregar(salida, Patron.ESTRATEGIA, t, t.linea, nombres.size() + " implementaciones: "
                        + String.join(", ", limitar(nombres, 4)) + (nombres.size() > 4 ? "…" : ""));
            }
        }
    }

    /** El mismo método (nombre y cuerpo) copiado en dos o más archivos. */
    private static void duplicados(List<Fuente> fuentes, List<Hallazgo> salida) {
        Map<String, List<Object[]>> porCuerpo = new LinkedHashMap<>();
        for (Fuente f : fuentes) {
            if (f.python) {
                continue;
            }
            for (Tipo t : f.tipos()) {
                if (t.anidado) {
                    continue;
                }
                for (Metodo m : t.metodos()) {
                    String normal = m.cuerpo.replaceAll("\\s+", "");
                    if (normal.length() < 60 || m.nombre.equals(t.nombre)) {
                        continue;
                    }
                    porCuerpo.computeIfAbsent(m.nombre + "|" + normal, k -> new ArrayList<>())
                            .add(new Object[] {t, m});
                }
            }
        }
        for (List<Object[]> copias : porCuerpo.values()) {
            Set<Path> archivos = new LinkedHashSet<>();
            copias.forEach(c -> archivos.add(((Tipo) c[0]).ruta));
            if (archivos.size() < 2) {
                continue;
            }
            List<String> nombres = new ArrayList<>();
            archivos.forEach(p -> nombres.add(p.getFileName().toString()));
            for (Object[] c : copias) {
                Tipo t = (Tipo) c[0];
                Metodo m = (Metodo) c[1];
                agregar(salida, Patron.DUPLICADO, t, m.linea, m.nombre + "() igual en " + archivos.size()
                        + " archivos: " + String.join(", ", limitar(new LinkedHashSet<>(nombres), 4)));
            }
        }
    }

    // ---------------------------------------------------------------- estilo de arquitectura

    private static final Set<String> CAPAS = Set.of("controller", "controllers", "controlador", "controladores",
            "service", "services", "servicio", "servicios", "repository", "repositories", "repositorio",
            "repositorios", "dao", "model", "models", "modelo", "modelos", "entity", "entities", "entidad",
            "entidades", "view", "views", "vista", "vistas", "dto", "dtos");
    private static final Set<String> HEXAGONAL = Set.of("domain", "dominio", "adapter", "adapters", "adaptador",
            "adaptadores", "port", "ports", "puerto", "puertos", "infrastructure", "infraestructura");
    private static final Set<String> CLEAN = Set.of("usecase", "usecases", "use_cases", "casosdeuso", "casos_de_uso",
            "interactors", "interactor");
    private static final Set<String> MVVM = Set.of("viewmodel", "viewmodels");
    private static final Set<String> COMPONENTES = Set.of("components", "componentes", "pages", "hooks", "screens");
    private static final Set<String> INTERFAZ = Set.of("ui", "gui", "vista", "vistas", "view", "views",
            "interfaz", "presentation", "presentacion");

    static Estilo estilo(Iterable<Path> archivos, Path raiz) {
        Map<String, Integer> carpetas = new TreeMap<>();
        List<List<String>> directorios = new ArrayList<>();
        for (Path p : archivos) {
            String rel = relativa(raiz, p);
            if (esPrueba(rel) || !esCodigo(p)) {
                continue;
            }
            List<String> partes = new ArrayList<>(Arrays.asList(rel.split("/")));
            partes.remove(partes.size() - 1);
            directorios.add(partes);
            for (String parte : partes) {
                carpetas.merge(parte.toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }
        List<String> hex = coinciden(carpetas, HEXAGONAL);
        List<String> clean = coinciden(carpetas, CLEAN);
        List<String> mvvm = coinciden(carpetas, MVVM);
        List<String> capas = coinciden(carpetas, CAPAS);
        List<String> comp = coinciden(carpetas, COMPONENTES);
        if (hex.size() >= 2) {
            return new Estilo("Hexagonal (puertos y adaptadores)", "El dominio está al centro y no conoce el mundo "
                    + "exterior; la base de datos, la web o la consola se conectan por adaptadores.", hex);
        }
        if (!clean.isEmpty()) {
            return new Estilo("Clean Architecture", "Capas concéntricas: entidades, casos de uso, adaptadores e "
                    + "infraestructura. Las dependencias apuntan siempre hacia el centro.", clean);
        }
        if (!mvvm.isEmpty()) {
            return new Estilo("MVVM", "La vista se enlaza a un ViewModel que expone el estado; el modelo no sabe "
                    + "nada de pantallas.", mvvm);
        }
        if (capas.size() >= 2) {
            return new Estilo("Por capas (MVC / N capas)", "El código se ordena por tipo técnico: controladores, "
                    + "servicios, repositorios, modelos. Fácil de entender; cada función nueva toca varias capas.",
                    capas);
        }
        if (!comp.isEmpty()) {
            return new Estilo("Basada en componentes", "La interfaz se arma con componentes reutilizables "
                    + "(típico de React, Vue o Svelte).", comp);
        }
        // Por funcionalidad: muchas carpetas hermanas bajo una raíz común de código.
        List<String> comun = raizDelCodigo(directorios);
        Set<String> hijas = new LinkedHashSet<>();
        for (List<String> d : directorios) {
            if (d.size() > comun.size()) {
                hijas.add(d.get(comun.size()));
            }
        }
        if (hijas.size() >= 3) {
            boolean conInterfaz = hijas.stream().anyMatch(h -> INTERFAZ.contains(h.toLowerCase(Locale.ROOT)));
            List<String> senales = new ArrayList<>(limitar(hijas, 6));
            return new Estilo(conInterfaz ? "Por funcionalidad, con capa de interfaz aparte"
                    : "Por funcionalidad (package by feature)", conInterfaz
                    ? "Cada carpeta es una función del producto con su lógica pura; la interfaz vive en su propia "
                    + "capa y conecta todo (núcleo funcional, cáscara imperativa)."
                    : "Cada carpeta es una función del producto con todo lo suyo adentro: cambiar una función "
                    + "toca un solo lugar.", senales);
        }
        return new Estilo("Sin una estructura marcada", "Proyecto pequeño o plano: todavía no hace falta más. "
                + "Cuando crezca, agrupar por funcionalidad suele ser el primer paso.", List.of());
    }

    private static List<String> coinciden(Map<String, Integer> carpetas, Set<String> claves) {
        List<String> salida = new ArrayList<>();
        for (String c : carpetas.keySet()) {
            if (claves.contains(c)) {
                salida.add(c);
            }
        }
        return salida;
    }

    /** Baja mientras una sola carpeta concentre al menos el 75 % de los archivos de código. */
    private static List<String> raizDelCodigo(List<List<String>> directorios) {
        List<String> raiz = new ArrayList<>();
        while (true) {
            Map<String, Integer> hijas = new HashMap<>();
            int total = 0;
            for (List<String> d : directorios) {
                if (d.size() >= raiz.size() && d.subList(0, raiz.size()).equals(raiz)) {
                    total++;
                    if (d.size() > raiz.size()) {
                        hijas.merge(d.get(raiz.size()), 1, Integer::sum);
                    }
                }
            }
            String mayor = null;
            for (Map.Entry<String, Integer> e : hijas.entrySet()) {
                if (e.getValue() * 4 >= total * 3 ) {
                    mayor = e.getKey();
                }
            }
            if (mayor == null || total == 0) {
                return raiz;
            }
            raiz.add(mayor);
        }
    }

    // ---------------------------------------------------------------- utilidades

    private static void agregar(List<Hallazgo> salida, Patron patron, Tipo t, int linea, String senal) {
        salida.add(new Hallazgo(patron, t.ruta, linea, t.nombre, senal));
    }

    private static int contar(Pattern p, String texto) {
        Matcher m = p.matcher(texto);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    private static List<String> limitar(Set<String> valores, int maximo) {
        return valores.stream().limit(maximo).toList();
    }

    static boolean esCodigo(Path p) {
        String n = p.getFileName() == null ? "" : p.getFileName().toString();
        int punto = n.lastIndexOf('.');
        return punto > 0 && EXTENSIONES.contains(n.substring(punto + 1).toLowerCase(Locale.ROOT))
                && !n.endsWith(".d.ts") && !n.endsWith(".min.js");
    }

    static boolean esPrueba(String rel) {
        String r = rel.toLowerCase(Locale.ROOT);
        String n = r.substring(r.lastIndexOf('/') + 1);
        return r.contains("/test/") || r.startsWith("test/") || r.contains("/tests/") || r.startsWith("tests/")
                || r.contains("__tests__/") || n.matches(".*(test|tests|spec)\\.[a-z]+")
                || n.matches(".*\\.(test|spec)\\.[a-z]+") || n.startsWith("test_");
    }

    private static String relativa(Path raiz, Path p) {
        try {
            return (raiz != null && p.startsWith(raiz) ? raiz.relativize(p) : p).toString().replace('\\', '/');
        } catch (IllegalArgumentException e) {
            return p.toString().replace('\\', '/');
        }
    }

    // ---------------------------------------------------------------- lectura del código

    private static final Pattern DECLARACION = Pattern.compile("(?m)^([ \\t]*)((?:(?:public|private|protected|"
            + "internal|static|final|abstract|sealed|open|data|export|default|partial|readonly|declare|strictfp|"
            + "non-sealed|enum(?=\\s+class))\\s+)*)(class|interface|record|enum|object)\\s+([A-Z]\\w*)"
            + "((?:(?!\\b(?:class|interface|object)\\b)[^{;])*)(\\{)?");
    private static final Pattern DECLARACION_PY = Pattern.compile(
            "(?m)^([ \\t]*)class\\s+([A-Za-z_]\\w*)\\s*(?:\\(([^)]*)\\))?\\s*:");
    private static final Pattern METODO = Pattern.compile("(?m)^[ \\t]*((?:(?:public|private|protected|internal|"
            + "static|final|abstract|synchronized|override|async|virtual|open|suspend|default|native|fun|"
            + "function)\\s+)*)(?:<[^>]*>\\s*)?([\\w<>\\[\\],.?]+\\s+)?(\\w+)\\s*\\(([^;{}]*)\\)\\s*"
            + "(?:throws[^{;]*|:[^{;=]*)?\\{");
    private static final Pattern FIRMA = Pattern.compile("(?m)^[ \\t]*(?:(?:public|abstract|default|static)\\s+)*"
            + "(?:<[^>]*>\\s*)?(?:[\\w<>\\[\\],.?]+\\s+)?(\\w+)\\s*\\(([^;{}]*)\\)\\s*(?::[^;{=]*)?;");
    private static final Pattern METODO_PY = Pattern.compile("(?m)^[ \\t]+def\\s+(\\w+)\\s*\\(([^)]*)\\)");
    private static final Set<String> NO_METODOS = Set.of("if", "for", "while", "switch", "catch", "synchronized",
            "return", "new", "else", "do", "try", "foreach", "using", "lock", "when", "with", "until", "function");

    private static final class Fuente {
        final Path ruta;
        final String limpio;
        final String sinComentarios;
        final boolean python;
        final int[] lineas;
        private List<Tipo> tipos;

        Fuente(Path ruta, String texto) {
            this.ruta = ruta;
            this.python = ruta.toString().endsWith(".py");
            this.limpio = limpiar(texto, python, false);
            this.sinComentarios = limpiar(texto, python, true);
            List<Integer> inicios = new ArrayList<>();
            inicios.add(0);
            for (int i = 0; i < limpio.length(); i++) {
                if (limpio.charAt(i) == '\n') {
                    inicios.add(i + 1);
                }
            }
            lineas = inicios.stream().mapToInt(Integer::intValue).toArray();
        }

        int linea(int offset) {
            int i = Arrays.binarySearch(lineas, offset);
            return (i >= 0 ? i : -i - 2) + 1;
        }

        List<Tipo> tipos() {
            if (tipos == null) {
                tipos = python ? tiposPython() : tiposC();
            }
            return tipos;
        }

        private List<Tipo> tiposC() {
            List<Tipo> salida = new ArrayList<>();
            Matcher m = DECLARACION.matcher(limpio);
            while (m.find()) {
                int inicio = m.start(4);
                int abre = m.group(6) != null ? m.start(6) : -1;
                int cierra = abre >= 0 ? cerrar(limpio, abre) : m.end();
                String cuerpo = abre >= 0 ? limpio.substring(abre, cierra) : "";
                String modificadores = m.group(2) == null ? "" : m.group(2);
                boolean anidado = false;
                for (Tipo t : salida) {
                    if (inicio > t.desde && inicio < t.hasta) {
                        anidado = true;
                        break;
                    }
                }
                Tipo t = new Tipo(this, m.group(4), m.group(3), modificadores, padresC(m.group(5)), cuerpo, abre,
                        cierra, linea(inicio), anidado, false, m.group(5));
                salida.add(t);
            }
            return salida;
        }

        private List<Tipo> tiposPython() {
            List<Tipo> salida = new ArrayList<>();
            Matcher m = DECLARACION_PY.matcher(limpio);
            while (m.find()) {
                int sangria = m.group(1).length();
                int fin = m.end();
                int i = limpio.indexOf('\n', m.end());
                while (i >= 0 && i + 1 < limpio.length()) {
                    int siguiente = limpio.indexOf('\n', i + 1);
                    String linea = limpio.substring(i + 1, siguiente < 0 ? limpio.length() : siguiente);
                    if (!linea.isBlank() && linea.length() - linea.stripLeading().length() <= sangria) {
                        break;
                    }
                    fin = siguiente < 0 ? limpio.length() : siguiente;
                    i = siguiente;
                }
                List<String> padres = new ArrayList<>();
                if (m.group(3) != null) {
                    for (String p : m.group(3).split(",")) {
                        String s = p.strip().replaceAll(".*\\.", "");
                        if (s.matches("[A-Z]\\w*")) {
                            padres.add(s);
                        }
                    }
                }
                int antes = Math.max(0, m.start() - 200);
                boolean dataclass = limpio.substring(antes, m.start()).matches("(?s).*@dataclass[^\\n]*\\n\\s*$");
                boolean abstracto = padres.contains("ABC") || limpio.substring(m.end(), fin).contains("@abstractmethod");
                Tipo t = new Tipo(this, m.group(2), "class", abstracto ? "abstract" : "", padres,
                        limpio.substring(m.end(), fin), m.end(), fin, linea(m.start(2)), sangria > 0, dataclass, "");
                salida.add(t);
            }
            return salida;
        }
    }

    private static final class Tipo {
        final Fuente fuente;
        final Path ruta;
        final String nombre;
        final String clase;
        final String modificadores;
        final boolean abstracto;
        final List<String> padres;
        final String cuerpo;
        final int desde;
        final int hasta;
        final int linea;
        final int lineas;
        final boolean anidado;
        final boolean python;
        final boolean dataclass;
        final String cabeza;
        private List<Metodo> metodos;

        Tipo(Fuente fuente, String nombre, String clase, String modificadores, List<String> padres, String cuerpo,
             int desde, int hasta, int linea, boolean anidado, boolean dataclass, String cabeza) {
            this.fuente = fuente;
            this.ruta = fuente.ruta;
            this.nombre = nombre;
            this.clase = clase;
            this.modificadores = modificadores;
            this.abstracto = modificadores.matches("(?s).*\\babstract\\b.*");
            this.padres = padres;
            this.cuerpo = cuerpo;
            this.desde = desde;
            this.hasta = hasta;
            this.linea = linea;
            this.lineas = (int) cuerpo.chars().filter(c -> c == '\n').count() + 1;
            this.anidado = anidado;
            this.python = fuente.python;
            this.dataclass = dataclass;
            this.cabeza = cabeza == null ? "" : cabeza;
        }

        int lineaDe(int offsetEnCuerpo) {
            return fuente.linea(Math.max(0, desde) + offsetEnCuerpo);
        }

        List<Metodo> metodos() {
            if (metodos != null) {
                return metodos;
            }
            metodos = new ArrayList<>();
            if (python) {
                Matcher m = METODO_PY.matcher(cuerpo);
                while (m.find()) {
                    String pars = m.group(2).replaceAll("^\\s*(self|cls)\\s*,?", "");
                    metodos.add(new Metodo(m.group(1), lineaDe(m.start(1)), contarParametros(pars), "",
                            !m.group(1).startsWith("_"), false));
                }
                return metodos;
            }
            Set<String> nombresDeTipos = new HashSet<>();
            fuente.tipos().forEach(o -> nombresDeTipos.add(o.nombre));
            Matcher m = METODO.matcher(cuerpo);
            while (m.find()) {
                String nombreMetodo = m.group(3);
                if (deOtroTipo(desde + m.start()) || nombresDeTipos.contains(nombreMetodo)) {
                    continue;
                }
                if (NO_METODOS.contains(nombreMetodo) || m.group(2) != null && NO_METODOS.contains(m.group(2).strip())
                        || m.group(2) != null && m.group(2).strip().equals("new")) {
                    continue;
                }
                int abre = m.end() - 1;
                int cierra = cerrar(cuerpo, abre);
                String mods = m.group(1) == null ? "" : m.group(1);
                boolean publico = mods.contains("public") || !mods.contains("private") && !mods.contains("protected")
                        && !ruta.toString().endsWith(".java");
                boolean sobrescribe = mods.contains("override")
                        || cuerpo.substring(Math.max(0, m.start() - 90), m.start()).contains("@Override");
                metodos.add(new Metodo(nombreMetodo, lineaDe(m.start(3)), contarParametros(m.group(4)),
                        fuente.sinComentarios.substring(desde + abre, desde + cierra), publico, sobrescribe));
            }
            if (clase.equals("interface")) {
                Matcher f = FIRMA.matcher(cuerpo);
                while (f.find()) {
                    if (!NO_METODOS.contains(f.group(1))) {
                        metodos.add(new Metodo(f.group(1), lineaDe(f.start(1)), contarParametros(f.group(2)), "",
                                true, false));
                    }
                }
            }
            // Los constructores no cuentan como métodos.
            metodos.removeIf(x -> x.nombre.equals(nombre) || x.nombre.equals("constructor") || x.nombre.equals("init"));
            return metodos;
        }

        /** ¿Esa posición del archivo cae dentro de un tipo anidado en este? */
        private boolean deOtroTipo(int posicion) {
            for (Tipo o : fuente.tipos()) {
                if (o != this && o.desde > desde && o.desde < hasta && posicion > o.desde && posicion < o.hasta) {
                    return true;
                }
            }
            return false;
        }

        /** Los parámetros de cada constructor, como texto. */
        List<String> parametrosConstructor() {
            List<String> salida = new ArrayList<>();
            if (clase.equals("record") && !cabeza.isEmpty()) {
                Matcher r = Pattern.compile("^\\s*\\(([^)]*)\\)").matcher(cabeza);
                if (r.find()) {
                    salida.add(r.group(1));
                }
            }
            Matcher m = Pattern.compile(python ? "def\\s+__init__\\s*\\(([^)]*)\\)"
                    : "(?<![\\w.])(?:" + Pattern.quote(nombre) + "|constructor|init)\\s*\\(([^)]*)\\)\\s*"
                    + "(?:throws[^{;]*)?\\{").matcher(cuerpo);
            while (m.find()) {
                salida.add(m.group(1));
            }
            return salida;
        }
    }

    private record Metodo(String nombre, int linea, int parametros, String cuerpo, boolean publico,
                          boolean sobrescribe) {
    }

    private static int contarParametros(String texto) {
        String t = texto.strip();
        while (t.matches("(?s).*<[^<>]*>.*")) {
            t = t.replaceAll("<[^<>]*>", "");
        }
        t = t.replaceAll("\\([^()]*\\)", "").replaceAll("\\[[^\\[\\]]*\\]", "").replaceAll("\\{[^{}]*\\}", "");
        if (t.isBlank()) {
            return 0;
        }
        return t.split(",").length;
    }

    private static List<String> padresC(String cabeza) {
        if (cabeza == null) {
            return List.of();
        }
        String t = cabeza;
        while (t.matches("(?s).*<[^<>]*>.*")) {
            t = t.replaceAll("<[^<>]*>", "");
        }
        while (t.matches("(?s).*\\([^()]*\\).*")) {
            t = t.replaceAll("\\([^()]*\\)", "");
        }
        Matcher clave = Pattern.compile("\\b(extends|implements)\\b|:").matcher(t);
        if (!clave.find()) {
            return List.of();
        }
        String resto = t.substring(clave.start()).replaceAll("\\b(extends|implements|where)\\b|:", ",");
        List<String> salida = new ArrayList<>();
        for (String parte : resto.split("[,\\s]+")) {
            String s = parte.replaceAll(".*\\.", "").strip();
            if (s.matches("[A-Z]\\w*") && !salida.contains(s)) {
                salida.add(s);
            }
        }
        return salida;
    }

    /** Índice justo después de la llave que cierra la que abre en {@code abre}. */
    static int cerrar(String texto, int abre) {
        int nivel = 0;
        for (int i = abre; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '{') {
                nivel++;
            } else if (c == '}') {
                nivel--;
                if (nivel == 0) {
                    return i + 1;
                }
            }
        }
        return texto.length();
    }

    /**
     * Borra comentarios y el contenido de los textos entre comillas, dejando el mismo largo y los mismos
     * saltos de línea: así las posiciones siguen sirviendo para saber la línea.
     */
    static String limpiar(String texto, boolean python) {
        return limpiar(texto, python, false);
    }

    /** Con {@code conservarTextos} solo borra comentarios: sirve para comparar código de verdad. */
    static String limpiar(String texto, boolean python, boolean conservarTextos) {
        char[] c = texto.toCharArray();
        int i = 0;
        int n = c.length;
        while (i < n) {
            if (!python && c[i] == '/' && i + 1 < n && c[i + 1] == '/' || python && c[i] == '#') {
                while (i < n && c[i] != '\n') {
                    c[i++] = ' ';
                }
            } else if (!python && c[i] == '/' && i + 1 < n && c[i + 1] == '*') {
                while (i < n && !(c[i] == '*' && i + 1 < n && c[i + 1] == '/')) {
                    if (c[i] != '\n') {
                        c[i] = ' ';
                    }
                    i++;
                }
                if (i < n) {
                    c[i++] = ' ';
                    c[i++] = ' ';
                }
            } else if (conservarTextos && (c[i] == '"' || c[i] == '\'' || c[i] == '`')) {
                char q = c[i++];
                while (i < n && c[i] != q && (q == '`' || c[i] != '\n')) {
                    i += c[i] == '\\' ? 2 : 1;
                }
                i++;
            } else if ((c[i] == '"' || python && c[i] == '\'') && i + 2 < n && c[i + 1] == c[i] && c[i + 2] == c[i]) {
                char q = c[i];
                i += 3;
                while (i < n && !(c[i] == q && i + 2 < n && c[i + 1] == q && c[i + 2] == q)) {
                    if (c[i] != '\n') {
                        c[i] = ' ';
                    }
                    i++;
                }
                i = Math.min(n, i + 3);
            } else if (c[i] == '"' || c[i] == '\'' || c[i] == '`') {
                char q = c[i++];
                while (i < n && c[i] != q && (q == '`' || c[i] != '\n')) {
                    if (c[i] == '\\' && i + 1 < n) {
                        c[i++] = ' ';
                    }
                    if (c[i] != '\n') {
                        c[i] = ' ';
                    }
                    i++;
                }
                i++;
            } else {
                i++;
            }
        }
        return new String(c);
    }
}
