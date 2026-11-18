package codice.git;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Git y GitHub para Códice. Llama a los programas git y gh sin pasar por un shell:
 * cada argumento va aparte, así un mensaje de commit no puede colar comandos.
 * La sesión de GitHub es la de gh; Códice nunca ve ni guarda el token.
 */
public final class Git {
    /** Lo que devolvió un comando. */
    public record Salida(int codigo, String texto) {
        public boolean ok() {
            return codigo == 0;
        }

        /** La línea más útil para mostrar si algo falló. */
        public String motivo() {
            String limpio = texto.strip();
            if (limpio.isEmpty()) {
                return "El comando terminó con código " + codigo + ".";
            }
            String[] lineas = limpio.split("\n");
            for (String linea : lineas) {
                String l = linea.strip();
                if (l.startsWith("fatal:") || l.startsWith("error:") || l.startsWith("!") || l.startsWith("hint:")) {
                    return l;
                }
            }
            return lineas[lineas.length - 1].strip();
        }
    }

    /** Un archivo con cambios. código es el par XY de git status. */
    public record Cambio(String ruta, String codigo) {
        public String etiqueta() {
            String c = codigo.trim();
            if (codigo.equals("??")) {
                return "nuevo";
            }
            if (c.contains("U") || codigo.equals("AA") || codigo.equals("DD")) {
                return "conflicto";
            }
            if (c.startsWith("D") || codigo.charAt(1) == 'D') {
                return "borrado";
            }
            if (c.startsWith("A")) {
                return "agregado";
            }
            if (c.startsWith("R")) {
                return "renombrado";
            }
            return "modificado";
        }

        public String letra() {
            return switch (etiqueta()) {
                case "nuevo" -> "N";
                case "conflicto" -> "!";
                case "borrado" -> "B";
                case "agregado" -> "A";
                case "renombrado" -> "R";
                default -> "M";
            };
        }
    }

    /** La foto del repositorio. */
    public record Estado(boolean repo, String rama, String remota, int adelante, int atras, List<Cambio> cambios) {
        public static Estado sinRepo() {
            return new Estado(false, "", "", 0, 0, List.of());
        }
    }

    private static final Pattern ADELANTE = Pattern.compile("ahead (\\d+)");
    private static final Pattern ATRAS = Pattern.compile("behind (\\d+)");
    private static final Pattern CODIGO = Pattern.compile("\\b([A-Z0-9]{4}-[A-Z0-9]{4})\\b");

    private final Path carpeta;
    private final String git;
    private final String gh;

    public Git(Path carpeta) {
        this(carpeta, buscar("git", "/usr/bin/git", "/opt/homebrew/bin/git", "/usr/local/bin/git"),
                buscar("gh", "/opt/homebrew/bin/gh", "/usr/local/bin/gh", "/usr/bin/gh"));
    }

    Git(Path carpeta, String git, String gh) {
        this.carpeta = carpeta;
        this.git = git;
        this.gh = gh;
    }

    public Path carpeta() {
        return carpeta;
    }

    public boolean hayGit() {
        return git != null;
    }

    public boolean hayGh() {
        return gh != null;
    }

    public Estado estado() {
        if (git == null || carpeta == null) {
            return Estado.sinRepo();
        }
        Salida s = git("status", "--porcelain=v1", "-b", "-z", "--untracked-files=all");
        if (!s.ok()) {
            return Estado.sinRepo();
        }
        return leerEstado(s.texto());
    }

    static Estado leerEstado(String crudo) {
        String rama = "";
        String remota = "";
        int adelante = 0;
        int atras = 0;
        List<Cambio> cambios = new ArrayList<>();
        String[] partes = crudo.split("\0");
        for (int i = 0; i < partes.length; i++) {
            String p = partes[i];
            if (p.isEmpty()) {
                continue;
            }
            if (p.startsWith("## ")) {
                String cabeza = p.substring(3);
                int corchete = cabeza.indexOf(" [");
                String nombres = corchete >= 0 ? cabeza.substring(0, corchete) : cabeza;
                if (nombres.startsWith("No commits yet on ")) {
                    nombres = nombres.substring("No commits yet on ".length());
                } else if (nombres.startsWith("Initial commit on ")) {
                    nombres = nombres.substring("Initial commit on ".length());
                }
                int puntos = nombres.indexOf("...");
                rama = puntos >= 0 ? nombres.substring(0, puntos) : nombres;
                remota = puntos >= 0 ? nombres.substring(puntos + 3) : "";
                Matcher m = ADELANTE.matcher(cabeza);
                if (m.find()) {
                    adelante = Integer.parseInt(m.group(1));
                }
                m = ATRAS.matcher(cabeza);
                if (m.find()) {
                    atras = Integer.parseInt(m.group(1));
                }
                continue;
            }
            if (p.length() < 4) {
                continue;
            }
            String codigo = p.substring(0, 2);
            cambios.add(new Cambio(p.substring(3), codigo));
            if (codigo.charAt(0) == 'R' || codigo.charAt(0) == 'C') {
                i++; // En -z, el nombre anterior viene en la parte siguiente.
            }
        }
        return new Estado(true, rama, remota, adelante, atras, List.copyOf(cambios));
    }

    public Salida iniciar() {
        return git("init", "-b", "main");
    }

    /** Agrega y confirma solo los archivos elegidos. */
    public Salida commit(String mensaje, List<String> rutas) {
        if (mensaje == null || mensaje.isBlank()) {
            return new Salida(1, "Escribe un mensaje para el commit.");
        }
        if (rutas == null || rutas.isEmpty()) {
            return new Salida(1, "Elige al menos un archivo.");
        }
        List<String> agregar = new ArrayList<>(List.of("add", "-A", "--"));
        agregar.addAll(rutas);
        Salida a = git(agregar.toArray(String[]::new));
        if (!a.ok()) {
            return a;
        }
        List<String> confirmar = new ArrayList<>(List.of("commit", "-m", mensaje.strip(), "--"));
        confirmar.addAll(rutas);
        return git(confirmar.toArray(String[]::new));
    }

    /** Sube la rama. La primera vez la enlaza con origin. */
    public Salida subir() {
        Estado e = estado();
        if (!tieneOrigin()) {
            return new Salida(1, "Este repositorio no está en GitHub todavía. Usa «Publicar en GitHub».");
        }
        if (e.remota().isEmpty()) {
            return git("push", "-u", "origin", "HEAD");
        }
        return git("push");
    }

    public Salida traer() {
        return git("pull", "--ff-only");
    }

    public Salida diff(Cambio cambio) {
        if (!cambio.codigo().equals("??")) {
            Salida s = git("diff", "HEAD", "--", cambio.ruta());
            if (s.ok()) {
                return s;
            }
            // Sin commits todavía no hay HEAD: se muestra entero, como nuevo.
        }
        return comoNuevo(cambio);
    }

    private Salida comoNuevo(Cambio cambio) {
        try {
            Path archivo = carpeta.resolve(cambio.ruta()).normalize();
            if (!archivo.startsWith(carpeta) || !Files.isRegularFile(archivo) || Files.size(archivo) > 400_000) {
                return new Salida(0, "(archivo nuevo)");
            }
            StringBuilder b = new StringBuilder("Archivo nuevo: " + cambio.ruta() + "\n\n");
            for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
                b.append('+').append(linea).append('\n');
            }
            return new Salida(0, b.toString());
        } catch (IOException e) {
            return new Salida(0, "(archivo nuevo, no se pudo leer)");
        }
    }

    /** Los cambios con sus líneas agregadas y borradas, para sugerir el mensaje del commit. */
    public List<SugerenciaCommit.Archivo> conLineas(List<Cambio> cambios) {
        Map<String, int[]> lineas = new java.util.HashMap<>();
        Salida s = git("diff", "HEAD", "--numstat", "--no-renames");
        if (s.ok()) {
            lineas.putAll(leerNumstat(s.texto()));
        }
        List<SugerenciaCommit.Archivo> salida = new ArrayList<>();
        for (Cambio c : cambios) {
            int[] n = lineas.get(c.ruta());
            if (n == null && !c.etiqueta().equals("borrado")) {
                n = new int[] {contarLineas(c.ruta()), 0};
            }
            salida.add(new SugerenciaCommit.Archivo(c, n == null ? 0 : n[0], n == null ? 0 : n[1]));
        }
        return salida;
    }

    static Map<String, int[]> leerNumstat(String crudo) {
        Map<String, int[]> salida = new java.util.HashMap<>();
        for (String linea : crudo.split("\n")) {
            String[] p = linea.split("\t", 3);
            if (p.length < 3) {
                continue;
            }
            boolean binario = p[0].equals("-");
            try {
                salida.put(p[2].strip(), binario ? new int[] {-1, -1}
                        : new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1])});
            } catch (NumberFormatException e) {
                // Línea rara: se ignora.
            }
        }
        return salida;
    }

    private int contarLineas(String ruta) {
        try {
            Path archivo = carpeta.resolve(ruta).normalize();
            if (!archivo.startsWith(carpeta) || !Files.isRegularFile(archivo) || Files.size(archivo) > 2_000_000) {
                return 0;
            }
            try (var lineas = Files.lines(archivo, StandardCharsets.UTF_8)) {
                return (int) lineas.count();
            } catch (java.io.UncheckedIOException e) {
                return -1; // No es texto.
            }
        } catch (IOException e) {
            return 0;
        }
    }

    /** Un commit del historial. */
    public record Registro(String hash, java.time.LocalDateTime fecha, String asunto) {
    }

    private static final java.time.format.DateTimeFormatter FECHA_GIT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Mis commits (según user.email) entre dos instantes, del más nuevo al más viejo. */
    public List<Registro> registro(java.time.LocalDateTime desde, java.time.LocalDateTime hasta) {
        if (git == null || carpeta == null) {
            return List.of();
        }
        List<String> args = new ArrayList<>(List.of("log", "--no-merges", "--date=iso-strict",
                "--since=" + desde.format(FECHA_GIT), "--until=" + hasta.format(FECHA_GIT),"--pretty=format:%h%x1f%ad%x1f%s%x1e"));
        Salida correo = git("config", "user.email");
        if (correo.ok() && !correo.texto().isBlank()) {
            args.add("--author=" + correo.texto().strip());
        }
        Salida s = git(args.toArray(String[]::new));
        return s.ok() ? leerRegistro(s.texto()) : List.of();
    }

    static List<Registro> leerRegistro(String crudo) {
        List<Registro> salida = new ArrayList<>();
        for (String bloque : crudo.split("\u001e")) {
            String[] p = bloque.strip().split("\u001f", 3);
            if (p.length < 3) {
                continue;
            }
            try {
                salida.add(new Registro(p[0], java.time.OffsetDateTime.parse(p[1])
                        .atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime(), p[2].strip()));
            } catch (java.time.format.DateTimeParseException e) {
                // Fecha ilegible: se salta.
            }
        }
        return salida;
    }

    public boolean tieneOrigin() {
        return git("remote", "get-url", "origin").ok();
    }

    public String urlOrigin() {
        Salida s = git("remote", "get-url", "origin");
        return s.ok() ? s.texto().strip() : "";
    }

    /** La cuenta de GitHub con sesión en gh, o "" si no hay. */
    public String cuenta() {
        if (gh == null) {
            return "";
        }
        Salida s = gh(15, "api", "user", "--jq", ".login");
        return s.ok() ? s.texto().strip() : "";
    }

    /** Crea el repositorio en GitHub con el nombre de la carpeta y sube lo que haya. */
    public Salida publicar(String nombre, boolean publico) {
        if (gh == null) {
            return new Salida(1, "Falta GitHub CLI. Instálalo con: brew install gh");
        }
        return gh(120, "repo", "create", nombre, publico ? "--public" : "--private",
                "--source", carpeta.toString(), "--remote", "origin", "--push");
    }

    /** Abre la página del repositorio, o la de un pull request nuevo, en el navegador. */
    public Salida abrirEnGithub(boolean pullRequest) {
        if (gh == null) {
            return new Salida(1, "Falta GitHub CLI. Instálalo con: brew install gh");
        }
        return pullRequest ? gh(60, "pr", "create", "--web") : gh(30, "browse");
    }

    /**
     * Empieza el inicio de sesión de gh en el navegador. Devuelve el proceso para esperarlo
     * y avisa el código de un solo uso apenas aparece.
     */
    public Process iniciarSesion(java.util.function.Consumer<String> alCodigo) throws IOException {
        if (gh == null) {
            throw new IOException("Falta GitHub CLI. Instálalo con: brew install gh");
        }
        ProcessBuilder pb = new ProcessBuilder(gh, "auth", "login", "--web", "--hostname", "github.com",
                "--git-protocol", "https", "--skip-ssh-key");
        pb.directory(carpeta == null ? null : carpeta.toFile());
        pb.redirectErrorStream(true);
        entorno(pb.environment());
        Process p = pb.start();
        Thread lector = new Thread(() -> {
            try (InputStream in = p.getInputStream()) {
                byte[] buf = new byte[1024];
                StringBuilder todo = new StringBuilder();
                int n;
                boolean avisado = false;
                while ((n = in.read(buf)) > 0) {
                    todo.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                    Matcher m = CODIGO.matcher(todo);
                    if (!avisado && m.find()) {
                        avisado = true;
                        alCodigo.accept(m.group(1));
                        // gh espera Enter antes de abrir el navegador.
                        p.getOutputStream().write('\n');
                        p.getOutputStream().flush();
                    }
                }
            } catch (IOException ignored) {
                // El proceso terminó.
            }
        }, "codice-gh-login");
        lector.setDaemon(true);
        lector.start();
        return p;
    }

    /** Después de iniciar sesión, git usa la sesión de gh para push y pull. */
    public Salida enlazarGitConGh() {
        return gh == null ? new Salida(1, "Falta gh.") : gh(30, "auth", "setup-git");
    }

    public Salida git(String... argumentos) {
        return git(120, argumentos);
    }

    private Salida git(int segundos, String... argumentos) {
        if (git == null) {
            return new Salida(127, "No encuentro git. En Mac se instala con: xcode-select --install");
        }
        List<String> comando = new ArrayList<>();
        comando.add(git);
        comando.addAll(List.of(argumentos));
        return correr(comando, segundos);
    }

    /**
     * Clona {@code url} (ya pasada por {@link Clonacion#normalizar}) en {@code destino}, que no debe existir.
     * Los de GitHub van por gh, que trae la sesión para repos privados; el resto, por git.
     */
    public Salida clonar(String url, Path destino) {
        if (Files.exists(destino)) {
            return new Salida(1, "Ya existe una carpeta " + destino.getFileName() + " ahí. Elige otro lugar.");
        }
        if (gh != null && Clonacion.deGithub(url)) {
            return gh(600, "repo", "clone", url, destino.toString());
        }
        return git(600, "clone", "--", url, destino.toString());
    }

    private Salida gh(int segundos, String... argumentos) {
        List<String> comando = new ArrayList<>();
        comando.add(gh);
        comando.addAll(List.of(argumentos));
        return correr(comando, segundos);
    }

    private Salida correr(List<String> comando, int segundos) {
        ProcessBuilder pb = new ProcessBuilder(comando);
        if (carpeta != null) {
            pb.directory(carpeta.toFile());
        }
        pb.redirectErrorStream(true);
        entorno(pb.environment());
        try {
            Process p = pb.start();
            p.getOutputStream().close();
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            Thread lector = new Thread(() -> {
                try (InputStream in = p.getInputStream()) {
                    in.transferTo(salida);
                } catch (IOException ignored) {
                    // Se cortó la salida.
                }
            }, "codice-git");
            lector.start();
            if (!p.waitFor(segundos, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Salida(124, "Tardó más de " + segundos + " segundos y lo detuve.");
            }
            lector.join(2000);
            return new Salida(p.exitValue(), salida.toString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new Salida(127, e.getMessage() == null ? "No se pudo ejecutar." : e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Salida(130, "Interrumpido.");
        }
    }

    /** Sin preguntas por la terminal: Códice no tiene una. Y mensajes en inglés para poder leerlos. */
    private static void entorno(Map<String, String> env) {
        env.put("GIT_TERMINAL_PROMPT", "0");
        env.put("GH_PROMPT_DISABLED", "1");
        env.put("GH_NO_UPDATE_NOTIFIER", "1");
        env.put("GIT_EDITOR", "true");
        env.put("GIT_SEQUENCE_EDITOR", "true");
        env.put("LC_ALL", "C");
        env.put("LANG", "C");
        String path = env.getOrDefault("PATH", "");
        // Al abrir Códice desde el Finder, el PATH no trae Homebrew y git no encuentra gh.
        for (String extra : new String[] {"/opt/homebrew/bin", "/usr/local/bin"}) {
            if (!(":" + path + ":").contains(":" + extra + ":")) {
                path = path.isEmpty() ? extra : path + ":" + extra;
            }
        }
        env.put("PATH", path);
    }

    private static String buscar(String nombre, String... rutas) {
        for (String ruta : rutas) {
            if (Files.isExecutable(Path.of(ruta))) {
                return ruta;
            }
        }
        String path = System.getenv("PATH");
        if (path != null) {
            boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
            for (String dir : path.split(java.io.File.pathSeparator)) {
                Path p = Path.of(dir, windows ? nombre + ".exe" : nombre);
                if (Files.isExecutable(p)) {
                    return p.toString();
                }
            }
        }
        return null;
    }
}
