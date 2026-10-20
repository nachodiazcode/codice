package codice.editor;

import java.nio.file.Path;
import java.util.Locale;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

/**
 * Lenguajes que Códice sabe colorear. Angular, React, Tailwind y WordPress
 * no son lenguajes distintos: se reconocen por el archivo y se suman a la etiqueta.
 */
public enum Lenguaje {
    JAVASCRIPT("JavaScript", "Web", SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT, 2, "//", null, ".js"),
    TYPESCRIPT("TypeScript", "Web", SyntaxConstants.SYNTAX_STYLE_TYPESCRIPT, 2, "//", null, ".ts"),
    JSX("JSX", "Web", SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT, 2, "//", null, ".jsx"),
    TSX("TSX", "Web", SyntaxConstants.SYNTAX_STYLE_TYPESCRIPT, 2, "//", null, ".tsx"),
    VUE("Vue", "Web", SyntaxConstants.SYNTAX_STYLE_HTML, 2, "<!--", "-->", ".vue"),
    SVELTE("Svelte", "Web", SyntaxConstants.SYNTAX_STYLE_HTML, 2, "<!--", "-->", ".svelte"),
    HTML("HTML", "Web", SyntaxConstants.SYNTAX_STYLE_HTML, 2, "<!--", "-->", ".html"),
    CSS("CSS", "Estilos", SyntaxConstants.SYNTAX_STYLE_CSS, 2, "/*", "*/", ".css"),
    SASS("Sass", "Estilos", SyntaxConstants.SYNTAX_STYLE_CSS, 2, "//", null, ".scss"),
    LESS("Less", "Estilos", SyntaxConstants.SYNTAX_STYLE_LESS, 2, "//", null, ".less"),
    PHP("PHP", "Servidor", SyntaxConstants.SYNTAX_STYLE_PHP, 4, "//", null, ".php"),
    JAVA("Java", "Escritorio", SyntaxConstants.SYNTAX_STYLE_JAVA, 4, "//", null, ".java"),
    PYTHON("Python", "Código", SyntaxConstants.SYNTAX_STYLE_PYTHON, 4, "#", null, ".py"),
    KOTLIN("Kotlin", "Móvil", SyntaxConstants.SYNTAX_STYLE_KOTLIN, 4, "//", null, ".kt"),
    SWIFT("Swift", "Móvil", SyntaxConstants.SYNTAX_STYLE_KOTLIN, 4, "//", null, ".swift"),
    DART("Dart", "Móvil", SyntaxConstants.SYNTAX_STYLE_DART, 2, "//", null, ".dart"),
    GO("Go", "Servidor", SyntaxConstants.SYNTAX_STYLE_GO, 4, "//", null, ".go"),
    CSHARP("C#", "Servidor", SyntaxConstants.SYNTAX_STYLE_CSHARP, 4, "//", null, ".cs"),
    RUBY("Ruby", "Servidor", SyntaxConstants.SYNTAX_STYLE_RUBY, 2, "#", null, ".rb"),
    SCALA("Scala", "Servidor", SyntaxConstants.SYNTAX_STYLE_SCALA, 2, "//", null, ".scala"),
    GROOVY("Groovy", "Servidor", SyntaxConstants.SYNTAX_STYLE_GROOVY, 4, "//", null, ".groovy"),
    C("C", "Sistemas", SyntaxConstants.SYNTAX_STYLE_C, 4, "//", null, ".c"),
    CPP("C++", "Sistemas", SyntaxConstants.SYNTAX_STYLE_CPLUSPLUS, 4, "//", null, ".cpp"),
    RUST("Rust", "Sistemas", SyntaxConstants.SYNTAX_STYLE_RUST, 4, "//", null, ".rs"),
    R("R", "Ciencia", SyntaxConstants.SYNTAX_STYLE_NONE, 2, "#", null, ".r"),
    JULIA("Julia", "Ciencia", SyntaxConstants.SYNTAX_STYLE_NONE, 4, "#", null, ".jl"),
    HASKELL("Haskell", "Funcional", SyntaxConstants.SYNTAX_STYLE_NONE, 2, "--", null, ".hs"),
    ELIXIR("Elixir", "Funcional", SyntaxConstants.SYNTAX_STYLE_RUBY, 2, "#", null, ".exs"),
    CLOJURE("Clojure", "Funcional", SyntaxConstants.SYNTAX_STYLE_CLOJURE, 2, ";", null, ".clj"),
    LISP("Lisp", "Funcional", SyntaxConstants.SYNTAX_STYLE_LISP, 2, ";", null, ".lisp"),
    PASCAL("Pascal", "Clásicos", SyntaxConstants.SYNTAX_STYLE_DELPHI, 2, "//", null, ".pas"),
    COBOL("COBOL", "Clásicos", SyntaxConstants.SYNTAX_STYLE_NONE, 4, "*>", null, ".cob"),
    FORTRAN("Fortran", "Clásicos", SyntaxConstants.SYNTAX_STYLE_FORTRAN, 2, "!", null, ".f90"),
    ENSAMBLADOR("Ensamblador", "Clásicos", SyntaxConstants.SYNTAX_STYLE_ASSEMBLER_X86, 8, ";", null, ".asm"),
    VISUAL_BASIC("Visual Basic", "Clásicos", SyntaxConstants.SYNTAX_STYLE_VISUAL_BASIC, 4, "'", null, ".vb"),
    LUA("Lua", "Scripts", SyntaxConstants.SYNTAX_STYLE_LUA, 2, "--", null, ".lua"),
    PERL("Perl", "Scripts", SyntaxConstants.SYNTAX_STYLE_PERL, 4, "#", null, ".pl"),
    POWERSHELL("PowerShell", "Scripts", SyntaxConstants.SYNTAX_STYLE_POWERSHELL, 4, "#", null, ".ps1"),
    JSON("JSON", "Datos", SyntaxConstants.SYNTAX_STYLE_JSON, 2, null, null, ".json"),
    YAML("YAML", "Datos", SyntaxConstants.SYNTAX_STYLE_YAML, 2, "#", null, ".yml"),
    XML("XML", "Datos", SyntaxConstants.SYNTAX_STYLE_XML, 2, "<!--", "-->", ".xml"),
    SQL("SQL", "Datos", SyntaxConstants.SYNTAX_STYLE_SQL, 2, "--", null, ".sql"),
    MARKDOWN("Markdown", "Datos", SyntaxConstants.SYNTAX_STYLE_MARKDOWN, 2, null, null, ".md"),
    SHELL("Shell", "Datos", SyntaxConstants.SYNTAX_STYLE_UNIX_SHELL, 2, "#", null, ".sh"),
    ENTORNO("Entorno", "Datos", SyntaxConstants.SYNTAX_STYLE_ENV, 2, "#", null, ".env"),
    TEXTO("Texto", "Datos", SyntaxConstants.SYNTAX_STYLE_NONE, 2, null, null, ".txt");

    public final String nombre;
    public final String grupo;
    public final String estilo;
    public final int espacios;
    public final String prefijoComentario;
    public final String sufijoComentario;
    public final String extension;

    Lenguaje(String nombre, String grupo, String estilo, int espacios,
             String prefijoComentario, String sufijoComentario, String extension) {
        this.nombre = nombre;
        this.grupo = grupo;
        this.estilo = estilo;
        this.espacios = espacios;
        this.prefijoComentario = prefijoComentario;
        this.sufijoComentario = sufijoComentario;
        this.extension = extension;
    }

    public String etiqueta(Path ruta) {
        if (ruta == null) {
            return nombre;
        }
        String archivo = ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        if (this == JSX) {
            return "JSX · React";
        }
        if (this == TSX) {
            return "TSX · React";
        }
        if (archivo.endsWith(".component.ts") || archivo.endsWith(".component.html")
                || archivo.endsWith(".module.ts") || archivo.equals("angular.json")) {
            return nombre + " · Angular";
        }
        if (archivo.equals("tailwind.config.js") || archivo.equals("tailwind.config.ts")
                || archivo.equals("tailwind.config.cjs")) {
            return nombre + " · Tailwind";
        }
        if (archivo.equals("wp-config.php") || carpetaWordpress(ruta)) {
            return nombre + " · WordPress";
        }
        return nombre;
    }

    private static boolean carpetaWordpress(Path ruta) {
        for (Path parte : ruta) {
            String nombre = parte.toString().toLowerCase(Locale.ROOT);
            if (nombre.equals("wp-content") || nombre.equals("wp-includes") || nombre.equals("wp-admin")) {
                return true;
            }
        }
        return false;
    }

    /** Extensiones de los lenguajes que no tienen una regla propia arriba. */
    private static final java.util.Map<String, Lenguaje> EXTENSIONES = new java.util.HashMap<>();

    static {
        for (Lenguaje l : values()) {
            EXTENSIONES.putIfAbsent(l.extension, l);
        }
        String[][] mas = {{".kts", "KOTLIN"}, {".cc", "CPP"}, {".cxx", "CPP"}, {".hpp", "CPP"}, {".h", "C"},
                {".ex", "ELIXIR"}, {".cljs", "CLOJURE"}, {".lsp", "LISP"}, {".scm", "LISP"}, {".pp", "PASCAL"},
                {".cbl", "COBOL"}, {".cpy", "COBOL"}, {".f", "FORTRAN"}, {".f95", "FORTRAN"}, {".s", "ENSAMBLADOR"},
                {".bas", "VISUAL_BASIC"}, {".pm", "PERL"}, {".psm1", "POWERSHELL"}, {".rake", "RUBY"}};
        for (String[] m : mas) {
            EXTENSIONES.put(m[0], valueOf(m[1]));
        }
    }

    public static Lenguaje porNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return TEXTO;
        }
        String n = nombre.toLowerCase(Locale.ROOT);
        if (n.equals("dockerfile") || n.equals("makefile")) {
            return SHELL;
        }
        if (n.equals(".htaccess")) {
            return SHELL;
        }
        if (n.equals(".env") || n.startsWith(".env.")) {
            return ENTORNO;
        }
        if (n.endsWith(".jsx")) {
            return JSX;
        }
        if (n.endsWith(".tsx")) {
            return TSX;
        }
        if (n.endsWith(".mjs") || n.endsWith(".cjs") || n.endsWith(".js")) {
            return JAVASCRIPT;
        }
        if (n.endsWith(".mts") || n.endsWith(".cts") || n.endsWith(".ts")) {
            return TYPESCRIPT;
        }
        if (n.endsWith(".vue")) {
            return VUE;
        }
        if (n.endsWith(".svelte")) {
            return SVELTE;
        }
        if (n.endsWith(".htm") || n.endsWith(".html")) {
            return HTML;
        }
        if (n.endsWith(".scss") || n.endsWith(".sass")) {
            return SASS;
        }
        if (n.endsWith(".less")) {
            return LESS;
        }
        if (n.endsWith(".css")) {
            return CSS;
        }
        if (n.endsWith(".php") || n.endsWith(".phtml") || n.endsWith(".inc")) {
            return PHP;
        }
        if (n.endsWith(".java")) {
            return JAVA;
        }
        if (n.endsWith(".py")) {
            return PYTHON;
        }
        if (n.endsWith(".json")) {
            return JSON;
        }
        if (n.endsWith(".yml") || n.endsWith(".yaml")) {
            return YAML;
        }
        if (n.endsWith(".svg") || n.endsWith(".fxml") || n.endsWith(".xml")) {
            return XML;
        }
        if (n.endsWith(".sql")) {
            return SQL;
        }
        if (n.endsWith(".md") || n.endsWith(".markdown")) {
            return MARKDOWN;
        }
        if (n.endsWith(".sh") || n.endsWith(".bash") || n.endsWith(".zsh")) {
            return SHELL;
        }
        if (n.endsWith(".txt")) {
            return TEXTO;
        }
        int punto = n.lastIndexOf('.');
        Lenguaje otro = punto < 0 ? null : EXTENSIONES.get(n.substring(punto));
        return otro == null ? TEXTO : otro;
    }
}
