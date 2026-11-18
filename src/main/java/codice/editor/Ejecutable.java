package codice.editor;

import java.nio.file.Path;
import java.util.Locale;

/** Qué comando de consola corre un archivo según su extensión, con la ruta bien citada para el shell. */
public final class Ejecutable {
    private Ejecutable() {
    }

    /** Cómo se corre cada lenguaje del catálogo ({f} es el archivo; {tmp} un ejecutable temporal). */
    private static final java.util.Map<String, String> OTROS = java.util.Map.ofEntries(
            java.util.Map.entry("go", "go run {f}"),
            java.util.Map.entry("rs", "rustc {f} -o {tmp} && {tmp}"),
            java.util.Map.entry("c", "cc {f} -o {tmp} && {tmp}"),
            java.util.Map.entry("cpp", "c++ -std=c++17 {f} -o {tmp} && {tmp}"),
            java.util.Map.entry("kt", "kotlinc {f} -include-runtime -d {tmp}.jar && java -jar {tmp}.jar"),
            java.util.Map.entry("swift", "swift {f}"),
            java.util.Map.entry("dart", "dart run {f}"),
            java.util.Map.entry("rb", "ruby {f}"),
            java.util.Map.entry("groovy", "groovy {f}"),
            java.util.Map.entry("scala", "scala run {f}"),
            java.util.Map.entry("lua", "lua {f}"),
            java.util.Map.entry("pl", "perl {f}"),
            java.util.Map.entry("r", "Rscript {f}"),
            java.util.Map.entry("jl", "julia {f}"),
            java.util.Map.entry("hs", "runghc {f}"),
            java.util.Map.entry("exs", "elixir {f}"),
            java.util.Map.entry("clj", "clojure -M {f}"),
            java.util.Map.entry("lisp", "sbcl --script {f}"),
            java.util.Map.entry("pas", "fpc -o{tmp} {f} && {tmp}"),
            java.util.Map.entry("cob", "cobc -x -free -o {tmp} {f} && {tmp}"),
            java.util.Map.entry("f90", "gfortran {f} -o {tmp} && {tmp}"),
            java.util.Map.entry("ps1", "pwsh -File {f}"),
            java.util.Map.entry("sql", "sqlite3 :memory: < {f}"));

    /** El comando para ejecutar el archivo, o null si Códice no sabe cómo correrlo. */
    public static String comando(Path ruta, boolean windows) {
        if (ruta == null || ruta.getFileName() == null) {
            return null;
        }
        String nombre = ruta.getFileName().toString().toLowerCase(Locale.ROOT);
        String citado = citar(ruta, windows);
        if (nombre.endsWith(".js") || nombre.endsWith(".mjs") || nombre.endsWith(".cjs")) {
            return "node " + citado;
        }
        if (nombre.endsWith(".ts") || nombre.endsWith(".mts") || nombre.endsWith(".cts") || nombre.endsWith(".tsx")) {
            return "npx tsx " + citado;
        }
        if (nombre.endsWith(".php") || nombre.endsWith(".phtml")) {
            return "php " + citado;
        }
        if (nombre.endsWith(".java")) {
            return "java " + citado;
        }
        if (nombre.endsWith(".py")) {
            return "python3 " + citado;
        }
        if (nombre.endsWith(".sh") || nombre.endsWith(".bash") || nombre.endsWith(".zsh")) {
            return "sh " + citado;
        }
        int punto = nombre.lastIndexOf('.');
        String plantilla = punto < 0 ? null : OTROS.get(nombre.substring(punto + 1));
        if (plantilla == null || windows && plantilla.contains("&&")) {
            return null;
        }
        // Lo compilado queda en la carpeta temporal del sistema, no ensucia el proyecto.
        return plantilla.replace("{f}", citado).replace("{tmp}", "\"${TMPDIR:-/tmp}/codice-programa\"");
    }

    /** La ruta absoluta entre comillas, escapando las comillas que traiga el nombre. */
    public static String citar(Path ruta, boolean windows) {
        String texto = ruta.toAbsolutePath().toString();
        if (windows) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return "'" + texto.replace("'", "'\\''") + "'";
    }
}
