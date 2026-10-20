package codice.tiempo;

import codice.comun.ArchivoSeguro;
import codice.ia.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Todo lo de Tiempo en un solo archivo de texto legible (~/.codice/tiempo.json): notas, sesiones, lo que se
 * cobra por proyecto y los ajustes. Se escribe entero y de forma atómica; si el archivo está dañado se parte
 * de cero sin romper la aplicación.
 */
public final class Almacen {
    /** Ajustes de Tiempo. {@code tarifaHora} en la moneda elegida; 0 significa que aún no se define. */
    public record Config(Pomodoro.Ajustes pomodoro, long tarifaHora, double retencion, boolean sonido,
                         Moneda moneda) {
        /** Retención de referencia de la boleta de honorarios; cambia cada año: confirmar en sii.cl. */
        public static final double RETENCION_REFERENCIA = 15.25;
        public static final Config ESTANDAR = new Config(Pomodoro.Ajustes.ESTANDAR, 0, RETENCION_REFERENCIA, true,
                Moneda.CLP);

        public Config {
            tarifaHora = Math.max(0, tarifaHora);
            retencion = Math.max(0, Math.min(99, retencion));
            moneda = moneda == null ? Moneda.CLP : moneda;
        }

        /** Sin moneda: se asume CLP (los datos guardados antes de que existiera la elección). */
        public Config(Pomodoro.Ajustes pomodoro, long tarifaHora, double retencion, boolean sonido) {
            this(pomodoro, tarifaHora, retencion, sonido, Moneda.CLP);
        }

        public Config conMoneda(Moneda nueva) {
            return new Config(pomodoro, tarifaHora, retencion, sonido, nueva);
        }
    }

    /** Lo pactado en un proyecto: precio cerrado, tarifa propia y horas que se calculó que tomaría. */
    public record Proyecto(String id, long precio, long tarifa, int horasEstimadas) {
        public Proyecto {
            precio = Math.max(0, precio);
            tarifa = Math.max(0, tarifa);
            horasEstimadas = Math.max(0, horasEstimadas);
        }

        public String nombre() {
            if (id == null || id.isBlank()) {
                return "(sin carpeta)";
            }
            Path nombre = Path.of(id).getFileName();
            return nombre == null ? id : nombre.toString();
        }
    }

    private static final int DIAS_A_GUARDAR = 400;

    private final Path archivo;
    private final List<Nota> notas = new ArrayList<>();
    private final List<Sesion> sesiones = new ArrayList<>();
    private final Map<String, Proyecto> proyectos = new LinkedHashMap<>();
    private Config config = Config.ESTANDAR;

    public Almacen(Path archivo) {
        this.archivo = archivo;
    }

    public static Almacen deUsuario() {
        return cargar(Path.of(System.getProperty("user.home"), ".codice", "tiempo.json"));
    }

    /** Sin archivo: para pruebas de pantalla que no deben tocar lo del usuario. */
    public static Almacen enMemoria() {
        return new Almacen(null);
    }

    public static Almacen cargar(Path archivo) {
        Almacen a = new Almacen(archivo);
        if (archivo == null || !Files.isRegularFile(archivo)) {
            return a;
        }
        try {
            Object raiz = Json.leer(Files.readString(archivo, StandardCharsets.UTF_8));
            if (!(raiz instanceof Map<?, ?> mapa)) {
                return a;
            }
            a.leerNotas(mapa.get("notas"));
            a.leerSesiones(mapa.get("sesiones"));
            a.leerProyectos(mapa.get("proyectos"));
            a.leerConfig(mapa.get("config"));
        } catch (IOException | RuntimeException e) {
            // Archivo dañado o ilegible: se parte de cero; el original queda en disco hasta el próximo guardado.
        }
        return a;
    }

    private void leerNotas(Object datos) {
        if (datos instanceof List<?> lista) {
            for (Object o : lista) {
                try {
                    if (o instanceof Map<?, ?> m) {
                        notas.add(Nota.deMapa(m));
                    }
                } catch (RuntimeException e) {
                    // Una nota rota no tumba las demás.
                }
            }
        }
    }

    private void leerSesiones(Object datos) {
        LocalDateTime limite = LocalDateTime.now().minusDays(DIAS_A_GUARDAR);
        if (datos instanceof List<?> lista) {
            for (Object o : lista) {
                try {
                    if (o instanceof Map<?, ?> m) {
                        Sesion s = Sesion.deMapa(m);
                        if (s.fin().isAfter(limite)) {
                            sesiones.add(s);
                        }
                    }
                } catch (RuntimeException e) {
                    // Idem.
                }
            }
        }
    }

    private void leerProyectos(Object datos) {
        if (datos instanceof List<?> lista) {
            for (Object o : lista) {
                if (o instanceof Map<?, ?> m && m.get("id") != null) {
                    proyectos.put(m.get("id").toString(), new Proyecto(m.get("id").toString(), entero(m.get("precio")),
                            entero(m.get("tarifa")), (int) entero(m.get("horasEstimadas"))));
                }
            }
        }
    }

    private void leerConfig(Object datos) {
        if (datos instanceof Map<?, ?> m) {
            Pomodoro.Ajustes base = Pomodoro.Ajustes.ESTANDAR;
            Pomodoro.Ajustes p = new Pomodoro.Ajustes(
                    m.get("foco") == null ? base.focoMin() : (int) entero(m.get("foco")),
                    m.get("corta") == null ? base.cortaMin() : (int) entero(m.get("corta")),
                    m.get("larga") == null ? base.largaMin() : (int) entero(m.get("larga")),
                    m.get("cada") == null ? base.cadaCiclos() : (int) entero(m.get("cada")),
                    !Boolean.FALSE.equals(m.get("auto")));
            config = new Config(p, entero(m.get("tarifaHora")),
                    m.get("retencion") instanceof Number n ? n.doubleValue() : Config.RETENCION_REFERENCIA,
                    !Boolean.FALSE.equals(m.get("sonido")), Moneda.de(m.get("moneda")));
        }
    }

    private static long entero(Object valor) {
        return valor instanceof Number n ? n.longValue() : 0;
    }

    // ---------------------------------------------------------------- notas

    public List<Nota> notas() {
        return Collections.unmodifiableList(notas);
    }

    public Nota nota(String id) {
        for (Nota n : notas) {
            if (n.id().equals(id)) {
                return n;
            }
        }
        return null;
    }

    /** Agrega la nota o reemplaza la que tiene el mismo id. */
    public void guardarNota(Nota nota) {
        for (int i = 0; i < notas.size(); i++) {
            if (notas.get(i).id().equals(nota.id())) {
                notas.set(i, nota);
                return;
            }
        }
        notas.add(nota);
    }

    public void borrarNota(String id) {
        notas.removeIf(n -> n.id().equals(id));
    }

    // ---------------------------------------------------------------- sesiones

    public List<Sesion> sesiones() {
        return Collections.unmodifiableList(sesiones);
    }

    public void agregar(Sesion sesion) {
        sesiones.add(sesion);
    }

    // ---------------------------------------------------------------- proyectos y ajustes

    public Proyecto proyecto(String id) {
        return proyectos.getOrDefault(id == null ? "" : id, new Proyecto(id == null ? "" : id, 0, 0, 0));
    }

    public void proyecto(Proyecto proyecto) {
        proyectos.put(proyecto.id(), proyecto);
    }

    public List<Proyecto> proyectos() {
        return List.copyOf(proyectos.values());
    }

    public Config config() {
        return config;
    }

    public void config(Config nueva) {
        config = nueva == null ? Config.ESTANDAR : nueva;
    }

    /** Tarifa efectiva del proyecto: la suya si la tiene, si no la general. */
    public long tarifaDe(String proyectoId) {
        long propia = proyecto(proyectoId).tarifa();
        return propia > 0 ? propia : config.tarifaHora();
    }

    // ---------------------------------------------------------------- guardar

    public void guardar() throws IOException {
        if (archivo == null) {
            return;
        }
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("version", 1);
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("foco", config.pomodoro().focoMin());
        c.put("corta", config.pomodoro().cortaMin());
        c.put("larga", config.pomodoro().largaMin());
        c.put("cada", config.pomodoro().cadaCiclos());
        c.put("auto", config.pomodoro().autoSiguiente());
        c.put("tarifaHora", config.tarifaHora());
        c.put("retencion", config.retencion());
        c.put("sonido", config.sonido());
        c.put("moneda", config.moneda().codigo());
        raiz.put("config", c);
        List<Object> ps = new ArrayList<>();
        for (Proyecto p : proyectos.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.id());
            m.put("precio", p.precio());
            m.put("tarifa", p.tarifa());
            m.put("horasEstimadas", p.horasEstimadas());
            ps.add(m);
        }
        raiz.put("proyectos", ps);
        List<Object> ns = new ArrayList<>();
        notas.forEach(n -> ns.add(n.aMapa()));
        raiz.put("notas", ns);
        List<Object> ss = new ArrayList<>();
        sesiones.forEach(s -> ss.add(s.aMapa()));
        raiz.put("sesiones", ss);

        Files.createDirectories(archivo.toAbsolutePath().getParent());
        ArchivoSeguro.escribir(archivo, Json.escribir(raiz));
    }
}
