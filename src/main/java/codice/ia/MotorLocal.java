package codice.ia;

import codice.comun.ArchivoSeguro;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Motor que aprende del código de quien edita. Corre motor_ia.py aparte y le habla por stdin/stdout.
 * Todo queda en este equipo: ~/.codice/ia/cerebro.json. Si no hay Python, Códice sigue igual.
 */
public final class MotorLocal {
    public record Sugerencia(String palabra, boolean nueva) {
    }

    private static final int MAX_TEXTO = 400_000;
    private static MotorLocal unico;

    private final Path carpeta;
    private final Map<Long, CompletableFuture<Map<String, Object>>> pendientes = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();
    private final ExecutorService envios = Executors.newSingleThreadExecutor(r -> {
        Thread hilo = new Thread(r, "codice-motor-envios");
        hilo.setDaemon(true);
        return hilo;
    });
    private volatile Process proceso;
    private volatile BufferedWriter escritor;
    private volatile boolean listo;
    private volatile String problema = "Todavía no arrancó.";
    private int intentos;

    MotorLocal(Path carpeta) {
        this.carpeta = carpeta;
    }

    public static synchronized MotorLocal unico() {
        if (unico == null) {
            unico = new MotorLocal(Path.of(System.getProperty("user.home"), ".codice", "ia"));
            Runtime.getRuntime().addShutdownHook(new Thread(unico::apagar, "codice-motor-apagar"));
        }
        return unico;
    }

    /** Verdadero cuando el motor ya contestó. No bloquea. */
    public boolean activo() {
        Process p = proceso;
        return listo && p != null && p.isAlive();
    }

    public String problema() {
        return problema;
    }

    /** Arranca en segundo plano. Se puede llamar muchas veces. */
    public void encender() {
        envios.execute(this::asegurar);
    }

    public List<Sugerencia> sugerir(String lenguaje, String prefijo, String antes, List<String> opciones) {
        if (!activo()) {
            return List.of();
        }
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("op", "sugerir");
        pedido.put("lenguaje", lenguaje);
        pedido.put("prefijo", prefijo);
        pedido.put("antes", recortar(antes, 1500));
        pedido.put("opciones", opciones == null ? List.of() : opciones);
        Map<String, Object> respuesta = preguntar(pedido, 600);
        List<Sugerencia> salida = new ArrayList<>();
        if (respuesta != null && respuesta.get("palabras") instanceof List<?> lista) {
            for (Object o : lista) {
                if (o instanceof Map<?, ?> m && m.get("palabra") instanceof String palabra) {
                    salida.add(new Sugerencia(palabra, Boolean.TRUE.equals(m.get("nueva"))));
                }
            }
        }
        return salida;
    }

    public void aprender(String lenguaje, Path ruta, String texto) {
        if (ruta == null || texto == null || texto.length() > MAX_TEXTO) {
            return;
        }
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("op", "aprender");
        pedido.put("lenguaje", lenguaje);
        pedido.put("ruta", ruta.toAbsolutePath().normalize().toString());
        pedido.put("texto", texto);
        avisar(pedido);
    }

    public void elegida(String lenguaje, String palabra, List<String> saltadas, String antes) {
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("op", "elegida");
        pedido.put("lenguaje", lenguaje);
        pedido.put("palabra", palabra);
        pedido.put("saltadas", saltadas == null ? List.of() : saltadas);
        pedido.put("antes", recortar(antes, 400));
        avisar(pedido);
    }

    /** Resumen legible de lo aprendido. Puede tardar un poco: no llamar desde la pantalla. */
    public String estado() {
        asegurar();
        if (!activo()) {
            return "El motor local no está activo. " + problema;
        }
        Map<String, Object> respuesta = preguntar(Map.of("op", "estado"), 3000);
        if (respuesta == null || !(respuesta.get("lenguas") instanceof Map<?, ?> lenguas)) {
            return "El motor no contestó.";
        }
        if (lenguas.isEmpty()) {
            return "Todavía no aprendió nada. Abre o guarda archivos y elige sugerencias.";
        }
        StringBuilder salida = new StringBuilder();
        for (Map.Entry<?, ?> e : lenguas.entrySet()) {
            if (e.getValue() instanceof Map<?, ?> d) {
                salida.append(String.format(Locale.ROOT, "%s: %d archivos, %d palabras, %d sugerencias elegidas%n",
                        e.getKey(), entero(d.get("archivos")), entero(d.get("palabras")), entero(d.get("elegidas"))));
            }
        }
        salida.append("\nGuardado en ").append(respuesta.get("ruta"));
        return salida.toString();
    }

    public boolean olvidar() {
        asegurar();
        Map<String, Object> respuesta = preguntar(Map.of("op", "olvidar"), 3000);
        return respuesta != null && Boolean.TRUE.equals(respuesta.get("ok"));
    }

    public synchronized void apagar() {
        Process p = proceso;
        listo = false;
        if (p == null) {
            return;
        }
        try {
            BufferedWriter w = escritor;
            if (w != null) {
                w.close();
            }
            // Al cerrar stdin el motor guarda y termina solo.
            if (!p.waitFor(2, TimeUnit.SECONDS)) {
                p.destroy();
            }
        } catch (IOException | InterruptedException e) {
            p.destroy();
        }
        proceso = null;
    }

    private void avisar(Map<String, Object> pedido) {
        envios.execute(() -> {
            asegurar();
            if (activo()) {
                enviar(pedido);
            }
        });
    }

    private Map<String, Object> preguntar(Map<String, Object> pedido, long milis) {
        CompletableFuture<Map<String, Object>> futuro = enviar(pedido);
        if (futuro == null) {
            return null;
        }
        try {
            return futuro.get(milis, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    private CompletableFuture<Map<String, Object>> enviar(Map<String, Object> pedido) {
        BufferedWriter w = escritor;
        if (w == null) {
            return null;
        }
        long id = ids.incrementAndGet();
        Map<String, Object> conId = new LinkedHashMap<>(pedido);
        conId.put("id", id);
        CompletableFuture<Map<String, Object>> futuro = new CompletableFuture<>();
        pendientes.put(id, futuro);
        try {
            synchronized (w) {
                w.write(Json.escribir(conId));
                w.write('\n');
                w.flush();
            }
        } catch (IOException e) {
            pendientes.remove(id);
            listo = false;
            problema = "Se cortó la conexión con Python.";
            return null;
        }
        futuro.whenComplete((r, error) -> pendientes.remove(id));
        return futuro;
    }

    private synchronized void asegurar() {
        if (activo() || intentos >= 3) {
            return;
        }
        intentos++;
        Path script;
        try {
            script = extraerScript();
        } catch (IOException e) {
            problema = "No pude preparar motor_ia.py: " + e.getMessage();
            return;
        }
        for (List<String> python : comandosPython()) {
            if (arrancar(python, script)) {
                intentos = 0;
                problema = "";
                return;
            }
        }
        problema = "No encontré Python 3. Instálalo desde python.org y reinicia Códice.";
    }

    private boolean arrancar(List<String> python, Path script) {
        List<String> comando = new ArrayList<>(python);
        comando.add("-I");
        comando.add(script.toString());
        comando.add(carpeta.resolve("cerebro.json").toString());
        Process p;
        try {
            p = new ProcessBuilder(comando)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            return false;
        }
        BufferedReader lector = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
        CompletableFuture<Boolean> saludo = new CompletableFuture<>();
        Thread hilo = new Thread(() -> leer(lector, saludo), "codice-motor-lector");
        hilo.setDaemon(true);
        hilo.start();
        try {
            if (Boolean.TRUE.equals(saludo.get(8, TimeUnit.SECONDS))) {
                escritor = new BufferedWriter(new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8));
                proceso = p;
                listo = true;
                return true;
            }
        } catch (Exception ignored) {
            // Cae abajo y prueba el siguiente Python.
        }
        p.destroyForcibly();
        return false;
    }

    private void leer(BufferedReader lector, CompletableFuture<Boolean> saludo) {
        try {
            String linea;
            while ((linea = lector.readLine()) != null) {
                Object valor;
                try {
                    valor = Json.leer(linea);
                } catch (RuntimeException e) {
                    continue;
                }
                if (!(valor instanceof Map<?, ?> crudo)) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> mapa = (Map<String, Object>) crudo;
                if (Boolean.TRUE.equals(mapa.get("listo"))) {
                    saludo.complete(true);
                    continue;
                }
                long id = entero(mapa.get("id"));
                CompletableFuture<Map<String, Object>> futuro = pendientes.get(id);
                if (futuro != null) {
                    futuro.complete(mapa);
                }
            }
        } catch (IOException ignored) {
            // El proceso terminó.
        } finally {
            saludo.complete(false);
            listo = false;
            pendientes.values().forEach(f -> f.complete(null));
        }
    }

    Path extraerScript() throws IOException {
        byte[] bytes;
        try (InputStream entrada = MotorLocal.class.getResourceAsStream("/codice/ia/motor_ia.py")) {
            if (entrada == null) {
                throw new IOException("falta en el jar");
            }
            bytes = entrada.readAllBytes();
        }
        Files.createDirectories(carpeta);
        Path destino = carpeta.resolve("motor_ia.py");
        if (!Files.isRegularFile(destino) || !Arrays.equals(Files.readAllBytes(destino), bytes)) {
            ArchivoSeguro.escribir(destino, bytes);
        }
        return destino;
    }

    private static List<List<String>> comandosPython() {
        List<List<String>> salida = new ArrayList<>();
        String propio = System.getenv("CODICE_PYTHON");
        if (propio != null && !propio.isBlank()) {
            salida.add(List.of(propio.trim()));
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            salida.add(List.of("py", "-3"));
            salida.add(List.of("python"));
        } else {
            salida.add(List.of("python3"));
            salida.add(List.of("/opt/homebrew/bin/python3"));
            salida.add(List.of("/usr/local/bin/python3"));
            salida.add(List.of("/usr/bin/python3"));
        }
        return salida;
    }

    private static String recortar(String texto, int maximo) {
        if (texto == null) {
            return "";
        }
        return texto.length() > maximo ? texto.substring(texto.length() - maximo) : texto;
    }

    private static long entero(Object valor) {
        return valor instanceof Number n ? n.longValue() : -1;
    }
}
