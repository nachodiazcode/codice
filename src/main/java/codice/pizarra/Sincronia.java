package codice.pizarra;

import codice.git.Git;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Comparte la pizarra por git sin tocar el código del proyecto.
 * La pizarra vive en su propia rama (codice-pizarra), abierta en una carpeta aparte
 * con git worktree. Sincronizar es: commit de lo propio, traer lo ajeno, subir.
 * Si la carpeta no usa git, la pizarra queda solo en este equipo.
 */
public final class Sincronia {
    public static final String RAMA = "codice-pizarra";

    /** Cómo terminó una sincronización. */
    public record Resultado(boolean ok, boolean compartida, String mensaje) {
    }

    private final Path proyecto;
    private final Path casa;

    public Sincronia(Path proyecto) {
        this(proyecto, Path.of(System.getProperty("user.home"), ".codice", "pizarras"));
    }

    Sincronia(Path proyecto, Path casa) {
        this.proyecto = proyecto.toAbsolutePath().normalize();
        this.casa = casa;
    }

    /** Deja lista la carpeta de la pizarra y la devuelve. */
    public synchronized Path preparar() throws IOException {
        Git git = new Git(proyecto);
        Git.Salida raiz = git.git("rev-parse", "--show-toplevel");
        if (!git.hayGit() || !raiz.ok()) {
            Path local = casa.resolve(huella(proyecto.toString()) + "-local");
            Files.createDirectories(local);
            return local;
        }
        Path repo = Path.of(raiz.texto().strip());
        Path destino = casa.resolve(huella(repo.toString()));
        Git enRepo = new Git(repo);
        if (Files.exists(destino.resolve(".git"))) {
            Git w = new Git(destino);
            if (w.git("rev-parse", "--abbrev-ref", "HEAD").texto().strip().equals(RAMA)) {
                return destino;
            }
        }
        // Algo quedó a medias: se limpia y se vuelve a armar.
        enRepo.git("worktree", "prune");
        if (Files.exists(destino)) {
            borrarCarpeta(destino);
        }
        Files.createDirectories(destino.getParent());
        if (enRepo.tieneOrigin()) {
            enRepo.git("fetch", "origin", RAMA + ":refs/remotes/origin/" + RAMA);
        }
        if (!enRepo.git("rev-parse", "--verify", "--quiet", "refs/heads/" + RAMA).ok()) {
            if (enRepo.git("rev-parse", "--verify", "--quiet", "refs/remotes/origin/" + RAMA).ok()) {
                exigir(enRepo.git("branch", RAMA, "origin/" + RAMA));
            } else {
                // Rama nueva sin historia común con el código: arranca de un árbol vacío.
                String arbol = exigir(enRepo.git("mktree")).strip();
                String commit = exigir(enRepo.git("commit-tree", arbol, "-m", "Pizarra de Códice")).strip();
                exigir(enRepo.git("branch", RAMA, commit));
            }
        }
        exigir(enRepo.git("worktree", "add", destino.toString(), RAMA));
        return destino;
    }

    /** ¿El equipo ya usa la pizarra en este repositorio? Mira solo lo local, sin red. */
    public boolean enUso() {
        Git git = new Git(proyecto);
        return git.hayGit() && (git.git("rev-parse", "--verify", "--quiet", "refs/heads/" + RAMA).ok()
                || git.git("rev-parse", "--verify", "--quiet", "refs/remotes/origin/" + RAMA).ok());
    }

    /** ¿Hay un GitHub (origin) con el que compartir? */
    public boolean compartible() {
        Git git = new Git(proyecto);
        return git.hayGit() && git.git("rev-parse", "--show-toplevel").ok() && git.tieneOrigin();
    }

    public synchronized Resultado sincronizar() {
        Path carpeta;
        try {
            carpeta = preparar();
        } catch (IOException e) {
            return new Resultado(false, false, e.getMessage());
        }
        Git w = new Git(carpeta);
        if (!Files.exists(carpeta.resolve(".git"))) {
            return new Resultado(true, false, "Guardada solo en este equipo (la carpeta no usa git).");
        }
        w.git("add", "-A");
        if (!w.git("diff", "--cached", "--quiet").ok()) {
            Git.Salida c = w.git("commit", "-q", "-m", "Pizarra: cambios de " + yo());
            if (!c.ok()) {
                return new Resultado(false, false, c.motivo());
            }
        }
        if (!w.tieneOrigin()) {
            return new Resultado(true, false, "Guardada en git. Publica el proyecto en GitHub para compartirla.");
        }
        boolean remota = w.git("ls-remote", "--exit-code", "--heads", "origin", RAMA).ok();
        if (!remota && w.git("ls-files").texto().isBlank()) {
            // No se sube una rama vacía: GitHub la recibe con la primera historia.
            return new Resultado(true, false, "Crea la primera historia y se compartirá por GitHub.");
        }
        if (remota) {
            Git.Salida traer = w.git("pull", "--rebase", "-q", "origin", RAMA);
            if (!traer.ok() && !resolverChoques(w)) {
                w.git("rebase", "--abort");
                return new Resultado(false, true, traer.motivo());
            }
        }
        Git.Salida subir = w.git("push", "-q", "-u", "origin", RAMA);
        if (!subir.ok()) {
            return new Resultado(false, true, subir.motivo());
        }
        return new Resultado(true, true, "Pizarra al día con GitHub.");
    }

    /**
     * Si dos personas editaron la misma historia, gana la versión de este equipo,
     * que es la que se está subiendo ahora. Las demás historias se unen solas.
     */
    private static boolean resolverChoques(Git w) {
        for (int vuelta = 0; vuelta < 20; vuelta++) {
            String choques = w.git("diff", "--name-only", "--diff-filter=U").texto().strip();
            if (choques.isEmpty()) {
                return !w.git("rev-parse", "--verify", "--quiet", "REBASE_HEAD").ok();
            }
            for (String archivo : choques.split("\n")) {
                // En un rebase, «theirs» es el commit propio que se está reaplicando.
                w.git("checkout", "--theirs", "--", archivo.strip());
                w.git("add", "--", archivo.strip());
            }
            Git.Salida seguir = w.git("-c", "core.editor=true", "rebase", "--continue");
            if (seguir.ok()) {
                return true;
            }
        }
        return false;
    }

    /** El nombre de git de quien usa Códice, para firmar los cambios. */
    public String yo() {
        String nombre = new Git(proyecto).git("config", "user.name").texto().strip();
        return nombre.isEmpty() ? System.getProperty("user.name", "yo") : nombre;
    }

    private static String exigir(Git.Salida s) throws IOException {
        if (!s.ok()) {
            throw new IOException(s.motivo());
        }
        return s.texto();
    }

    private static String huella(String texto) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(texto.hashCode());
        }
    }

    private static void borrarCarpeta(Path dir) throws IOException {
        try (var paseo = Files.walk(dir)) {
            for (Path p : paseo.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }
}
