package codice.sala;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * El reproductor de la Sala: «Noches de código» (compuesta por Códice) y las canciones propias que la
 * persona deja en ~/.codice/musica (por ejemplo, las que hace con Suno). Todo se decodifica a PCM de 16 bits
 * en memoria y se toca con Java Sound; MP3 y M4A se convierten una vez con afconvert (macOS) o ffmpeg.
 */
public final class Reproductor {
    /** Una canción de la lista. {@code archivo} es null para la que compone Códice. */
    public record Pista(String titulo, String autor, Path archivo) {
        public boolean propia() {
            return archivo != null;
        }
    }

    public static final List<String> EXTENSIONES = List.of("wav", "aif", "aiff", "mp3", "m4a", "aac", "flac", "ogg");
    private static final Pista CODICE = new Pista(Instrumental.TITULO, "Códice · instrumental", null);
    private static Reproductor unico;

    private final Object cierre = new Object();
    private final List<Runnable> oyentes = new ArrayList<>();
    private List<Pista> lista = List.of(CODICE);
    private int indice;
    private byte[] pcm;
    private AudioFormat formato;
    private volatile int posicion;
    private volatile boolean sonando;
    private volatile float volumen = 0.6f;
    private volatile float nivel;
    private volatile String error = "";
    private Thread hilo;
    private SourceDataLine linea;
    private byte[] instrumental;

    public static Reproductor unico() {
        if (unico == null) {
            unico = new Reproductor();
        }
        return unico;
    }

    // ---------------------------------------------------------------- biblioteca

    public static Path carpeta() {
        return Path.of(System.getProperty("user.home"), ".codice", "musica");
    }

    /** La instrumental de Códice primero y después las canciones de la carpeta, por nombre. */
    public static List<Pista> buscar(Path carpeta) {
        List<Pista> salida = new ArrayList<>();
        salida.add(CODICE);
        if (carpeta != null && Files.isDirectory(carpeta)) {
            try (Stream<Path> archivos = Files.list(carpeta)) {
                archivos.filter(Files::isRegularFile).filter(p -> EXTENSIONES.contains(extension(p)))
                        .sorted().forEach(p -> salida.add(new Pista(titulo(p), "Tuya", p)));
            } catch (IOException e) {
                // Sin acceso a la carpeta: queda la de Códice.
            }
        }
        return salida;
    }

    /** «Lluvia en Valparaíso (Remastered).mp3» → «Lluvia en Valparaíso (Remastered)». */
    static String titulo(Path archivo) {
        String n = archivo.getFileName().toString();
        int punto = n.lastIndexOf('.');
        return (punto > 0 ? n.substring(0, punto) : n).replace('_', ' ').strip();
    }

    static String extension(Path archivo) {
        String n = archivo.getFileName().toString();
        int punto = n.lastIndexOf('.');
        return punto < 0 ? "" : n.substring(punto + 1).toLowerCase(Locale.ROOT);
    }

    public void actualizarLista() {
        Pista actual = pista();
        List<Pista> nueva = buscar(carpeta());
        synchronized (cierre) {
            lista = nueva;
            int i = nueva.indexOf(actual);
            indice = Math.max(0, i);
        }
        avisar();
    }

    public List<Pista> lista() {
        return lista;
    }

    public Pista pista() {
        List<Pista> l = lista;
        return l.get(Math.min(indice, l.size() - 1));
    }

    public int indice() {
        return indice;
    }

    // ---------------------------------------------------------------- estado

    public boolean sonando() {
        return sonando;
    }

    public float volumen() {
        return volumen;
    }

    public void volumen(float valor) {
        volumen = Math.max(0f, Math.min(1f, valor));
    }

    /** Nivel de lo que suena ahora (0..1), para el visualizador. */
    public float nivel() {
        return sonando ? nivel : 0f;
    }

    public String error() {
        return error;
    }

    public double segundos() {
        return formato == null ? 0 : posicion / (double) formato.getFrameSize() / formato.getFrameRate();
    }

    public double duracion() {
        if (pcm == null || formato == null) {
            return pista().propia() ? 0 : Instrumental.duracion();
        }
        return pcm.length / (double) formato.getFrameSize() / formato.getFrameRate();
    }

    public void alCambiar(Runnable oyente) {
        oyentes.add(oyente);
    }

    private void avisar() {
        for (Runnable r : List.copyOf(oyentes)) {
            r.run();
        }
    }

    // ---------------------------------------------------------------- controles

    /** Elige la canción {@code i} y, si estaba sonando, la toca desde el principio. */
    public void elegir(int i) {
        boolean seguir = sonando;
        detenerHilo();
        synchronized (cierre) {
            indice = Math.floorMod(i, lista.size());
            pcm = null;
            posicion = 0;
        }
        avisar();
        if (seguir) {
            tocar();
        }
    }

    public void siguiente() {
        elegir(indice + 1);
    }

    public void anterior() {
        if (segundos() > 3) {
            buscarSegundo(0);
        } else {
            elegir(indice - 1);
        }
    }

    public void buscarSegundo(double segundo) {
        AudioFormat f = formato;
        if (f == null || pcm == null) {
            return;
        }
        int cuadro = (int) (Math.max(0, Math.min(duracion(), segundo)) * f.getFrameRate());
        posicion = Math.min(pcm.length, cuadro * f.getFrameSize());
        avisar();
    }

    public void alternar() {
        if (sonando) {
            pausar();
        } else {
            tocar();
        }
    }

    /** Empieza a sonar. Decodifica la canción la primera vez (en este mismo hilo de fondo). */
    public void tocar() {
        if (sonando) {
            return;
        }
        sonando = true;
        error = "";
        avisar();
        Thread t = new Thread(this::bucle, "codice-sala");
        t.setDaemon(true);
        hilo = t;
        t.start();
    }

    public void pausar() {
        detenerHilo();
        avisar();
    }

    private void detenerHilo() {
        sonando = false;
        Thread actual = hilo;
        if (actual != null && actual != Thread.currentThread()) {
            try {
                actual.join(600);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (cierre) {
            if (linea != null) {
                linea.stop();
                linea.flush();
                linea.close();
                linea = null;
            }
        }
    }

    // ---------------------------------------------------------------- sonido

    private void bucle() {
        try {
            if (pcm == null) {
                cargar(pista());
                avisar();
            }
            SourceDataLine destino = AudioSystem.getSourceDataLine(formato);
            destino.open(formato, (int) formato.getFrameRate() / 5 * formato.getFrameSize());
            destino.start();
            synchronized (cierre) {
                linea = destino;
            }
            int marco = formato.getFrameSize();
            byte[] trozo = new byte[4096 / marco * marco];
            while (sonando) {
                int desde = posicion;
                if (desde >= pcm.length) {
                    destino.drain();
                    sonando = false;
                    javax.swing.SwingUtilities.invokeLater(this::alTerminar);
                    break;
                }
                int n = Math.min(trozo.length, pcm.length - desde);
                n -= n % marco;
                nivel = copiarConVolumen(pcm, desde, trozo, n, volumen);
                destino.write(trozo, 0, n);
                posicion = desde + n;
            }
        } catch (IOException | LineUnavailableException | UnsupportedAudioFileException | RuntimeException e) {
            sonando = false;
            error = mensaje(e);
            avisar();
        }
    }

    private void alTerminar() {
        siguiente();
        tocar();
    }

    private static String mensaje(Exception e) {
        if (e instanceof LineUnavailableException) {
            return "Este equipo no abrió el audio.";
        }
        if (e instanceof UnsupportedAudioFileException) {
            return "Ese formato no se puede tocar. Prueba con WAV o MP3.";
        }
        return e.getMessage() == null ? "No se pudo tocar la canción." : e.getMessage();
    }

    /** Copia aplicando el volumen y devuelve el nivel (RMS) del trozo. */
    static float copiarConVolumen(byte[] origen, int desde, byte[] destino, int n, float volumen) {
        double suma = 0;
        int muestras = 0;
        float g = volumen * volumen;
        for (int i = 0; i + 1 < n; i += 2) {
            int s = (short) ((origen[desde + i] & 0xFF) | (origen[desde + i + 1] << 8));
            int v = Math.round(s * g);
            destino[i] = (byte) v;
            destino[i + 1] = (byte) (v >> 8);
            suma += (double) v * v;
            muestras++;
        }
        return muestras == 0 ? 0f : (float) Math.min(1, Math.sqrt(suma / muestras) / 32767 * 3.2);
    }

    private void cargar(Pista p) throws IOException, UnsupportedAudioFileException {
        if (!p.propia()) {
            if (instrumental == null) {
                instrumental = Instrumental.aPcm(Instrumental.componer());
            }
            pcm = instrumental;
            formato = new AudioFormat(Instrumental.FRECUENCIA, 16, 2, true, false);
            return;
        }
        Path fuente = p.archivo();
        String ext = extension(fuente);
        if (!List.of("wav", "aif", "aiff").contains(ext)) {
            fuente = convertir(fuente);
        }
        try {
            leerPcm(fuente);
        } catch (IllegalArgumentException | UnsupportedAudioFileException e) {
            // Un WAV de 24 o 32 bits, por ejemplo: se pasa a 16 bits con la herramienta del sistema.
            leerPcm(convertir(p.archivo()));
        }
    }

    private void leerPcm(Path fuente) throws IOException, UnsupportedAudioFileException {
        try (AudioInputStream original = AudioSystem.getAudioInputStream(fuente.toFile())) {
            AudioFormat base = original.getFormat();
            AudioFormat pcm16 = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.getSampleRate(), 16,
                    base.getChannels(), base.getChannels() * 2, base.getSampleRate(), false);
            try (AudioInputStream convertido = AudioSystem.getAudioInputStream(pcm16, original)) {
                pcm = leerTodo(convertido);
                formato = pcm16;
            }
        }
    }

    private static byte[] leerTodo(InputStream entrada) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream(1 << 22);
        entrada.transferTo(salida);
        return salida.toByteArray();
    }

    /**
     * Pasa un MP3/M4A/… a WAV una sola vez y lo guarda junto a la carpeta de música (en .convertidas).
     * Usa afconvert, que viene con macOS, o ffmpeg si está instalado.
     */
    static Path convertir(Path origen) throws IOException {
        Path cache = carpeta().resolve(".convertidas");
        Files.createDirectories(cache);
        String clave = titulo(origen).replaceAll("[^\\p{L}\\p{N} ._-]", "_") + "-"
                + Long.toHexString(Files.size(origen) ^ Files.getLastModifiedTime(origen).toMillis()) + ".wav";
        Path destino = cache.resolve(clave);
        if (Files.isRegularFile(destino)) {
            return destino;
        }
        List<List<String>> intentos = List.of(
                List.of("/usr/bin/afconvert", "-f", "WAVE", "-d", "LEI16@44100", origen.toString(), destino.toString()),
                List.of("ffmpeg", "-y", "-loglevel", "error", "-i", origen.toString(), "-ar", "44100", "-ac", "2",
                        "-sample_fmt", "s16", destino.toString()),
                List.of("/opt/homebrew/bin/ffmpeg", "-y", "-loglevel", "error", "-i", origen.toString(), "-ar", "44100",
                        "-ac", "2", "-sample_fmt", "s16", destino.toString()));
        for (List<String> comando : intentos) {
            if (comando.get(0).startsWith("/") && !Files.isExecutable(Path.of(comando.get(0)))) {
                continue;
            }
            try {
                Process p = new ProcessBuilder(comando).redirectErrorStream(true).start();
                p.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
                if (p.waitFor(120, TimeUnit.SECONDS) && p.exitValue() == 0 && Files.isRegularFile(destino)) {
                    return destino;
                }
                p.destroyForcibly();
            } catch (IOException e) {
                // Esa herramienta no está: se prueba la siguiente.
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        Files.deleteIfExists(destino);
        throw new IOException("No pude abrir «" + titulo(origen) + "». Expórtala como WAV o MP3 desde Suno.");
    }
}
