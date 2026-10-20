package codice.editor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Crea la carpeta de un proyecto nuevo. Vacío es solo la carpeta; con un oficio,
 * lleva su archivo de inicio, un README y un .gitignore.
 */
public final class NuevoProyecto {
    /** Lo que quedó creado: la carpeta y el archivo para abrir primero (o null si es vacío). */
    public record Creado(Path carpeta, Path principal) {
    }

    private NuevoProyecto() {
    }

    /** Dónde se crean por defecto: ~/Códice/proyectos. */
    public static Path carpetaPorDefecto() {
        return Path.of(System.getProperty("user.home"), "Códice", "proyectos");
    }

    /** null si el nombre sirve; si no, el motivo en una frase. */
    public static String problema(Path padre, String nombre) {
        String n = nombre == null ? "" : nombre.strip();
        if (n.isEmpty()) {
            return "Ponle un nombre al proyecto.";
        }
        if (n.equals(".") || n.equals("..") || n.contains("/") || n.contains("\\") || n.contains(":")) {
            return "El nombre no puede tener / \\ : ni ser «.» o «..».";
        }
        Path destino = padre.resolve(n);
        if (Files.exists(destino) && !vacia(destino)) {
            return "Ya hay una carpeta «" + n + "» con archivos ahí.";
        }
        return null;
    }

    public static Creado crear(Path padre, String nombre, Oficio oficio) throws IOException {
        String motivo = problema(padre, nombre);
        if (motivo != null) {
            throw new IOException(motivo);
        }
        Path carpeta = Files.createDirectories(padre.resolve(nombre.strip()));
        if (oficio == null) {
            return new Creado(carpeta, null);
        }
        Path principal = carpeta.resolve(oficio.alias + oficio.lenguaje.extension);
        Files.writeString(principal, oficio.plantilla(), StandardCharsets.UTF_8);
        Files.writeString(carpeta.resolve("README.md"), "# " + nombre.strip() + "\n\n"
                + oficio.nombre + ". " + oficio.detalle + "\n", StandardCharsets.UTF_8);
        Files.writeString(carpeta.resolve(".gitignore"), gitignore(oficio), StandardCharsets.UTF_8);
        return new Creado(carpeta, principal);
    }

    /** Un proyecto desde el catálogo de lenguajes: archivo principal, README con cómo correrlo y .gitignore. */
    public static Creado crearDesde(Path padre, String nombre, Inicios.Inicio inicio) throws IOException {
        if (inicio.oficio() != null) {
            Creado c = crear(padre, nombre, inicio.oficio());
            escribirReadme(c.carpeta(), nombre, inicio);
            return c;
        }
        String motivo = problema(padre, nombre);
        if (motivo != null) {
            throw new IOException(motivo);
        }
        Path carpeta = Files.createDirectories(padre.resolve(nombre.strip()));
        Path principal = carpeta.resolve(inicio.nombreArchivo());
        Files.writeString(principal, inicio.contenido(), StandardCharsets.UTF_8);
        escribirReadme(carpeta, nombre, inicio);
        Files.writeString(carpeta.resolve(".gitignore"), gitignore(inicio.lenguaje()), StandardCharsets.UTF_8);
        return new Creado(carpeta, principal);
    }

    private static void escribirReadme(Path carpeta, String nombre, Inicios.Inicio inicio) throws IOException {
        Files.writeString(carpeta.resolve("README.md"), "# " + nombre.strip() + "\n\n"
                + inicio.nombre() + ": " + inicio.lema() + ".\n\n"
                + "## Para ejecutarlo\n\n```sh\n" + inicio.ejecutar() + "\n```\n\n"
                + "Necesitas: " + inicio.necesitas() + ".\n\n_Creado con Códice._\n", StandardCharsets.UTF_8);
    }

    static String gitignore(Lenguaje lenguaje) {
        StringBuilder b = new StringBuilder(".DS_Store\n.env\n.env.*\n");
        switch (lenguaje) {
            case KOTLIN, SCALA, GROOVY, CLOJURE -> b.append("*.class\n*.jar\nbuild/\ntarget/\n.gradle/\n");
            case C, CPP, PASCAL, COBOL, FORTRAN, ENSAMBLADOR -> b.append("*.o\n*.out\nprincipal\nhola\n");
            case RUST -> b.append("target/\nmain\n");
            case GO -> b.append("bin/\n");
            case CSHARP, VISUAL_BASIC -> b.append("bin/\nobj/\n");
            case DART -> b.append(".dart_tool/\nbuild/\n");
            case SWIFT -> b.append(".build/\nDerivedData/\n");
            case RUBY -> b.append(".bundle/\nvendor/\n");
            case ELIXIR -> b.append("_build/\ndeps/\n");
            case HASKELL -> b.append("dist-newstyle/\n.stack-work/\n");
            case R -> b.append(".Rhistory\n.RData\n");
            default -> b.append("");
        }
        return b.toString();
    }

    static String gitignore(Oficio oficio) {
        StringBuilder b = new StringBuilder(".DS_Store\n.env\n.env.*\n");
        switch (oficio) {
            case JAVA -> b.append("*.class\ntarget/\nout/\n");
            case PYTHON -> b.append("__pycache__/\n*.pyc\n.venv/\n");
            case PHP, WORDPRESS -> b.append("vendor/\n");
            default -> b.append("node_modules/\ndist/\n");
        }
        return b.toString();
    }

    /** Un nombre libre en esa carpeta: «mi-proyecto», «mi-proyecto-2»… */
    public static String nombreLibre(Path padre, String base) {
        String limpio = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        if (!Files.exists(padre.resolve(limpio))) {
            return limpio;
        }
        for (int i = 2; i < 1000; i++) {
            if (!Files.exists(padre.resolve(limpio + "-" + i))) {
                return limpio + "-" + i;
            }
        }
        return limpio + "-" + System.currentTimeMillis();
    }

    private static boolean vacia(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (Stream<Path> hijos = Files.list(dir)) {
            return hijos.findAny().isEmpty();
        } catch (IOException e) {
            return false;
        }
    }
}
