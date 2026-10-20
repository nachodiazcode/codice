package codice.git;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Propone un mensaje de commit al estilo Conventional Commits, como lo escribiría alguien que lleva el
 * sprint ordenado: tipo correcto, alcance, asunto corto en imperativo, cuerpo con lo que cambia, la
 * historia de usuario al pie y consejos cuando el commit mezcla demasiado. Todo local, sin red.
 */
public final class SugerenciaCommit {
    private SugerenciaCommit() {
    }

    /** Un archivo del commit con sus líneas agregadas y borradas (-1 si es binario o no se sabe). */
    public record Archivo(String ruta, String etiqueta, int agregadas, int borradas) {
        public Archivo {
            ruta = ruta == null ? "" : ruta.replace('\\', '/');
            etiqueta = etiqueta == null ? "modificado" : etiqueta;
        }

        public Archivo(Git.Cambio cambio, int agregadas, int borradas) {
            this(cambio.ruta(), cambio.etiqueta(), agregadas, borradas);
        }

        boolean nuevo() {
            return etiqueta.equals("nuevo") || etiqueta.equals("agregado");
        }

        int lineas() {
            return Math.max(0, agregadas) + Math.max(0, borradas);
        }
    }

    /** El mensaje propuesto y lo que conviene revisar antes de confirmarlo. */
    public record Sugerencia(String tipo, String alcance, String asunto, List<String> cuerpo, String historia,
                             List<String> avisos) {
        public Sugerencia {
            cuerpo = List.copyOf(cuerpo);
            avisos = List.copyOf(avisos);
        }

        public String encabezado() {
            return tipo + (alcance.isEmpty() ? "" : "(" + alcance + ")") + ": " + asunto;
        }

        public String mensaje() {
            StringBuilder b = new StringBuilder(encabezado());
            if (!cuerpo.isEmpty()) {
                b.append("\n\n");
                for (String linea : cuerpo) {
                    b.append("- ").append(linea).append('\n');
                }
                b.setLength(b.length() - 1);
            }
            if (!historia.isEmpty()) {
                b.append("\n\nRefs: ").append(historia);
            }
            return b.toString();
        }
    }

    /** Historias como HU-12, US-7 o JIRA-123 en el nombre de la rama o en el título de la tarea. */
    private static final Pattern HISTORIA = Pattern.compile("(?i)(?<![A-Za-z0-9])([a-z]{2,6})[-_ ]?(\\d{1,6})(?!\\d)");
    private static final Set<String> NO_HISTORIA = Set.of("utf", "sha", "md", "html", "css", "es", "iso", "v", "rc",
            "java", "py", "node", "h", "x", "web", "api");
    private static final int MAX_ASUNTO = 64;
    private static final int MAX_CUERPO = 8;

    private enum Clase { CODIGO, PRUEBA, DOCS, BUILD, CI, ESTILO, OTRO }

    /**
     * @param archivos lo que entra al commit
     * @param rama     la rama actual (feat/HU-12-exportar, fix/login…), puede ser vacía
     * @param tarea    el título de la tarea activa en Tiempo, puede ser vacío
     */
    public static Sugerencia sugerir(List<Archivo> archivos, String rama, String tarea) {
        rama = rama == null ? "" : rama.strip();
        tarea = tarea == null ? "" : tarea.strip();
        if (archivos == null || archivos.isEmpty()) {
            return new Sugerencia("chore", "", "elige qué archivos entran al commit", List.of(), "",
                    List.of("Marca al menos un archivo."));
        }
        Map<Clase, List<Archivo>> porClase = new LinkedHashMap<>();
        for (Archivo a : archivos) {
            porClase.computeIfAbsent(clase(a.ruta()), k -> new ArrayList<>()).add(a);
        }
        String historia = historia(rama);
        if (historia.isEmpty()) {
            historia = historia(tarea);
        }
        String tipo = tipo(archivos, porClase, rama, tarea);
        String alcance = alcance(archivos);
        if (archivos.size() == 1 && alcance.equals(limpio(base(archivos.get(0).ruta())))
                && !porClase.containsKey(Clase.CODIGO)) {
            alcance = ""; // «docs(readme): actualizar README» repite lo mismo dos veces.
        }
        String asunto = asunto(tipo, archivos, porClase, tarea, historia);
        int espacio = MAX_ASUNTO - tipo.length() - (alcance.isEmpty() ? 0 : alcance.length() + 2) - 2;
        asunto = recortar(asunto, Math.max(20, espacio));
        return new Sugerencia(tipo, alcance, asunto, cuerpo(archivos), historia,
                avisos(archivos, porClase, rama, historia));
    }

    // ---------------------------------------------------------------- tipo

    private static String tipo(List<Archivo> archivos, Map<Clase, List<Archivo>> porClase, String rama,
                               String tarea) {
        String pista = pistaDeRama(rama);
        Set<Clase> clases = porClase.keySet();
        if (clases.equals(Set.of(Clase.PRUEBA))) {
            return "test";
        }
        if (clases.equals(Set.of(Clase.DOCS))) {
            return "docs";
        }
        if (clases.equals(Set.of(Clase.CI)) || clases.equals(Set.of(Clase.CI, Clase.BUILD))) {
            return "ci";
        }
        if (clases.equals(Set.of(Clase.BUILD))) {
            return "build";
        }
        if (!pista.isEmpty()) {
            return pista;
        }
        if (pareceArreglo(tarea)) {
            return "fix";
        }
        boolean todoBorrado = archivos.stream().allMatch(a -> a.etiqueta().equals("borrado"));
        boolean todoRenombrado = archivos.stream().allMatch(a -> a.etiqueta().equals("renombrado"));
        if (todoBorrado || todoRenombrado) {
            return "refactor";
        }
        List<Archivo> codigo = new ArrayList<>();
        codigo.addAll(porClase.getOrDefault(Clase.CODIGO, List.of()));
        codigo.addAll(porClase.getOrDefault(Clase.ESTILO, List.of()));
        if (codigo.isEmpty()) {
            return "chore";
        }
        if (codigo.stream().anyMatch(Archivo::nuevo)) {
            return "feat";
        }
        int mas = 0;
        int menos = 0;
        for (Archivo a : codigo) {
            mas += Math.max(0, a.agregadas());
            menos += Math.max(0, a.borradas());
        }
        if (mas + menos > 0 && mas + menos <= 12 && Math.abs(mas - menos) <= 2) {
            return "fix"; // Pocas líneas cambiadas por otras: casi siempre es un arreglo puntual.
        }
        if (menos > mas) {
            return "refactor";
        }
        return "feat";
    }

    private static String pistaDeRama(String rama) {
        String r = rama.toLowerCase(Locale.ROOT);
        int barra = r.indexOf('/');
        String prefijo = barra > 0 ? r.substring(0, barra) : "";
        return switch (prefijo) {
            case "feat", "feature", "funcion", "historia", "story" -> "feat";
            case "fix", "bugfix", "hotfix", "bug", "arreglo" -> "fix";
            case "refactor" -> "refactor";
            case "docs", "doc" -> "docs";
            case "test", "tests" -> "test";
            case "perf" -> "perf";
            case "chore" -> "chore";
            default -> "";
        };
    }

    private static boolean pareceArreglo(String texto) {
        String t = texto.toLowerCase(Locale.ROOT);
        return t.matches(".*\\b(arregl|corrig|correg|error|bug|falla|fallo|crash|repar).*");
    }

    // ---------------------------------------------------------------- clases de archivo

    private static Clase clase(String ruta) {
        String r = ruta.toLowerCase(Locale.ROOT);
        String nombre = r.substring(r.lastIndexOf('/') + 1);
        if (r.startsWith(".github/workflows/") || r.startsWith(".gitlab-ci") || r.startsWith(".circleci/")
                || nombre.equals("jenkinsfile") || nombre.equals(".travis.yml")) {
            return Clase.CI;
        }
        if (r.contains("/test/") || r.startsWith("test/") || r.startsWith("tests/") || r.contains("/tests/")
                || r.contains("__tests__/") || nombre.matches(".*(test|tests|spec)\\.[a-z]+")
                || nombre.matches("test_.*\\.py") || nombre.matches(".*\\.(test|spec)\\.[a-z]+")) {
            return Clase.PRUEBA;
        }
        if (nombre.endsWith(".md") || nombre.endsWith(".txt") || nombre.endsWith(".rst") || nombre.endsWith(".adoc")
                || r.startsWith("docs/") || r.startsWith("doc/") || nombre.startsWith("license")
                || nombre.startsWith("changelog")) {
            return Clase.DOCS;
        }
        if (Set.of("pom.xml", "build.gradle", "build.gradle.kts", "settings.gradle", "package.json",
                "package-lock.json", "yarn.lock", "pnpm-lock.yaml", "requirements.txt", "pyproject.toml",
                "cargo.toml", "cargo.lock", "go.mod", "go.sum", "gemfile", "gemfile.lock", "dockerfile",
                "docker-compose.yml", "makefile", ".gitignore", ".editorconfig", "tsconfig.json").contains(nombre)) {
            return Clase.BUILD;
        }
        if (nombre.endsWith(".css") || nombre.endsWith(".scss") || nombre.endsWith(".sass") || nombre.endsWith(".less")) {
            return Clase.ESTILO;
        }
        if (nombre.matches(".*\\.(java|kt|js|jsx|ts|tsx|py|rb|go|rs|c|h|cpp|hpp|cs|php|swift|html|vue|svelte|sql|sh)")) {
            return Clase.CODIGO;
        }
        return Clase.OTRO;
    }

    // ---------------------------------------------------------------- alcance

    private static final Set<String> RAICES = Set.of("src", "main", "java", "kotlin", "resources", "test", "tests",
            "lib", "app", "source", "pkg", "internal", "com", "org", "net", "io", "js", "ts", "scripts");

    private static String alcance(List<Archivo> archivos) {
        List<List<String>> carpetas = new ArrayList<>();
        for (Archivo a : archivos) {
            List<String> partes = new ArrayList<>(List.of(a.ruta().split("/")));
            partes.remove(partes.size() - 1);
            partes.removeIf(p -> RAICES.contains(p.toLowerCase(Locale.ROOT)) || p.isEmpty() || p.startsWith("."));
            carpetas.add(partes);
        }
        int comun = 0;
        prefijo:
        while (true) {
            String parte = null;
            for (List<String> c : carpetas) {
                if (c.size() <= comun) {
                    break prefijo;
                }
                if (parte == null) {
                    parte = c.get(comun);
                } else if (!parte.equals(c.get(comun))) {
                    break prefijo;
                }
            }
            comun++;
        }
        // Si lo común es solo el paquete raíz, manda la subcarpeta que más se repite.
        Map<String, Integer> votos = new LinkedHashMap<>();
        for (List<String> c : carpetas) {
            if (c.size() > comun) {
                votos.merge(c.get(comun), 1, Integer::sum);
            }
        }
        String ganador = votos.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse("");
        if (!ganador.isEmpty() && votos.get(ganador) * 10 >= archivos.size() * 6) {
            return limpio(ganador);
        }
        if (comun > 0) {
            return limpio(carpetas.get(0).get(comun - 1));
        }
        if (archivos.size() == 1) {
            String nombre = base(archivos.get(0).ruta());
            return nombre.length() <= 18 ? limpio(nombre) : "";
        }
        return "";
    }

    private static String limpio(String alcance) {
        return alcance.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9áéíóúñ_-]+", "-").replaceAll("^-|-$", "");
    }

    // ---------------------------------------------------------------- asunto

    private static String asunto(String tipo, List<Archivo> archivos, Map<Clase, List<Archivo>> porClase,
                                 String tarea, String historia) {
        String deTarea = tarea.isEmpty() ? "" : sinHistoria(tarea, historia);
        if (!deTarea.isEmpty() && !tipo.equals("test") && !tipo.equals("docs") && !tipo.equals("build")
                && !tipo.equals("ci")) {
            return minuscula(deTarea);
        }
        List<Archivo> principales = new ArrayList<>(porClase.getOrDefault(Clase.CODIGO, List.of()));
        principales.addAll(porClase.getOrDefault(Clase.ESTILO, List.of()));
        if (principales.isEmpty()) {
            principales = archivos;
        }
        String nombres = nombres(principales);
        boolean nuevos = principales.stream().allMatch(Archivo::nuevo);
        return switch (tipo) {
            case "test" -> (nuevos ? "agregar pruebas de " : "actualizar pruebas de ") + nombres;
            case "docs" -> (nuevos ? "documentar " : "actualizar ") + nombres;
            case "build" -> "actualizar configuración de compilación (" + nombres + ")";
            case "ci" -> "ajustar la integración continua";
            case "fix" -> "corregir " + nombres;
            case "refactor" -> archivos.stream().allMatch(a -> a.etiqueta().equals("borrado"))
                    ? "eliminar " + nombres
                    : archivos.stream().allMatch(a -> a.etiqueta().equals("renombrado"))
                    ? "renombrar " + nombres : "reorganizar " + nombres;
            case "feat" -> (nuevos ? "agregar " : "mejorar ") + nombres;
            case "perf" -> "acelerar " + nombres;
            default -> "actualizar " + nombres;
        };
    }

    private static String nombres(List<Archivo> archivos) {
        Set<String> unicos = new LinkedHashSet<>();
        for (Archivo a : archivos) {
            String b = base(a.ruta());
            if (clase(a.ruta()) == Clase.PRUEBA) {
                b = b.replaceAll("(?i)(_?tests?|_?spec|\\.test|\\.spec)$", "").replaceAll("^(?i)test_", "");
            }
            if (!b.isEmpty()) {
                unicos.add(b);
            }
        }
        List<String> lista = new ArrayList<>(unicos);
        if (lista.isEmpty()) {
            return "archivos";
        }
        if (lista.size() == 1) {
            return lista.get(0);
        }
        if (lista.size() == 2) {
            return lista.get(0) + " y " + lista.get(1);
        }
        return lista.get(0) + ", " + lista.get(1) + " y " + (lista.size() - 2) + " más";
    }

    private static String sinHistoria(String texto, String historia) {
        String t = texto;
        if (!historia.isEmpty()) {
            t = t.replaceAll("(?i)\\[?" + Pattern.quote(historia).replace("-", "\\E[-_ ]?\\Q") + "\\]?[:·\\-–]?", "");
        }
        return t.replaceAll("\\s+", " ").replaceAll("[.。]+$", "").strip();
    }

    // ---------------------------------------------------------------- cuerpo

    private static List<String> cuerpo(List<Archivo> archivos) {
        if (archivos.size() == 1 && archivos.get(0).lineas() < 40) {
            return List.of();
        }
        List<Archivo> orden = new ArrayList<>(archivos);
        orden.sort((a, b) -> Integer.compare(b.lineas(), a.lineas()));
        List<String> salida = new ArrayList<>();
        for (Archivo a : orden) {
            if (salida.size() == MAX_CUERPO - 1 && orden.size() > MAX_CUERPO) {
                salida.add("…y " + (orden.size() - salida.size()) + " archivos más");
                break;
            }
            String verbo = switch (a.etiqueta()) {
                case "nuevo", "agregado" -> "Agrega";
                case "borrado" -> "Elimina";
                case "renombrado" -> "Renombra";
                default -> "Cambia";
            };
            String lineas = a.agregadas() < 0 ? " (binario)"
                    : a.etiqueta().equals("borrado") ? ""
                    : a.lineas() == 0 ? "" : " (+" + a.agregadas() + (a.borradas() > 0 ? " −" + a.borradas() : "") + ")";
            salida.add(verbo + " " + a.ruta().substring(a.ruta().lastIndexOf('/') + 1) + lineas);
        }
        return salida;
    }

    // ---------------------------------------------------------------- avisos de scrum master

    private static List<String> avisos(List<Archivo> archivos, Map<Clase, List<Archivo>> porClase, String rama,
                                       String historia) {
        List<String> avisos = new ArrayList<>();
        if (archivos.stream().anyMatch(a -> a.etiqueta().equals("conflicto"))) {
            avisos.add("Hay conflictos sin resolver: arréglalos antes del commit.");
        }
        for (Archivo a : archivos) {
            String nombre = a.ruta().substring(a.ruta().lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (nombre.equals(".env") || nombre.startsWith(".env.") && !nombre.endsWith(".example")
                    || nombre.endsWith(".pem") || nombre.endsWith(".key") || nombre.equals("id_rsa")) {
                avisos.add("Incluye " + nombre + ": revisa que no subas contraseñas ni llaves.");
                break;
            }
        }
        Set<String> temas = new LinkedHashSet<>();
        for (Clase c : porClase.keySet()) {
            switch (c) {
                case CODIGO, ESTILO, PRUEBA -> temas.add("código");
                case DOCS -> temas.add("documentación");
                case BUILD, CI -> temas.add("configuración");
                default -> {
                }
            }
        }
        if (temas.size() >= 2 && archivos.size() >= 3) {
            avisos.add("Mezcla " + String.join(" y ", temas) + ": conviene dividirlo en " + temas.size()
                    + " commits.");
        } else {
            Set<String> zonas = new LinkedHashSet<>();
            for (Archivo a : porClase.getOrDefault(Clase.CODIGO, List.of())) {
                zonas.add(alcance(List.of(a)));
            }
            if (zonas.size() >= 4) {
                avisos.add("Toca " + zonas.size() + " zonas distintas (" + String.join(", ", zonas.stream().limit(4)
                        .toList()) + "): ¿son una sola historia?");
            }
        }
        int lineas = archivos.stream().mapToInt(Archivo::lineas).sum();
        if (lineas > 400 || archivos.size() > 15) {
            avisos.add("Commit grande (" + archivos.size() + " archivos, " + lineas
                    + " líneas): los commits pequeños se revisan mejor.");
        }
        boolean hayCodigo = porClase.containsKey(Clase.CODIGO);
        int lineasCodigo = porClase.getOrDefault(Clase.CODIGO, List.of()).stream().mapToInt(Archivo::lineas).sum();
        if (hayCodigo && !porClase.containsKey(Clase.PRUEBA) && lineasCodigo >= 30) {
            avisos.add("Cambias " + lineasCodigo + " líneas de código sin tocar pruebas: ¿falta un test?");
        }
        String r = rama.toLowerCase(Locale.ROOT);
        if ((r.equals("main") || r.equals("master")) && historia.isEmpty()) {
            avisos.add("Trabajas directo en " + rama + ": una rama por historia (feat/HU-12-…) ordena el sprint.");
        }
        return avisos;
    }

    // ---------------------------------------------------------------- utilidades

    static String historia(String texto) {
        if (texto == null) {
            return "";
        }
        Matcher m = HISTORIA.matcher(texto);
        while (m.find()) {
            String clave = m.group(1);
            if (NO_HISTORIA.contains(clave.toLowerCase(Locale.ROOT))) {
                continue;
            }
            // Solo cuenta si estaba escrito como clave: HU-12, hu_12, JIRA-123 (no «sprint 3»).
            String escrito = texto.substring(m.start(), m.end());
            if (!escrito.matches("(?i)[a-z]+[-_]\\d+") && !escrito.equals(escrito.toUpperCase(Locale.ROOT))) {
                continue;
            }
            return clave.toUpperCase(Locale.ROOT) + "-" + m.group(2);
        }
        return "";
    }

    private static String base(String ruta) {
        String nombre = ruta.substring(ruta.lastIndexOf('/') + 1);
        int punto = nombre.indexOf('.', 1);
        return punto > 0 ? nombre.substring(0, punto) : nombre;
    }

    private static String minuscula(String texto) {
        if (texto.length() > 1 && Character.isUpperCase(texto.charAt(0)) && !Character.isUpperCase(texto.charAt(1))) {
            return Character.toLowerCase(texto.charAt(0)) + texto.substring(1);
        }
        return texto;
    }

    private static String recortar(String texto, int maximo) {
        if (texto.length() <= maximo) {
            return texto;
        }
        int corte = texto.lastIndexOf(' ', maximo - 1);
        return (corte > maximo / 2 ? texto.substring(0, corte) : texto.substring(0, maximo - 1)) + "…";
    }
}
