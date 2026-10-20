package codice.editor;

import codice.editor.Simbolos.Simbolo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Los símbolos de todos los archivos de código de la carpeta abierta, para «ir a la definición»
 * y «buscar símbolo en el proyecto». Se arma en segundo plano y nunca lee archivos grandes.
 */
public final class IndiceSimbolos {
    public record Ubicacion(Path ruta, Simbolo simbolo) {
    }

    public static final int MAXIMO_ARCHIVOS = 6000;
    public static final long MAXIMO_BYTES = 1_000_000;

    private final ExecutorService hilo = Executors.newSingleThreadExecutor(tarea -> {
        Thread t = new Thread(tarea, "indice-simbolos");
        t.setDaemon(true);
        return t;
    });
    private final AtomicInteger generacion = new AtomicInteger();
    private volatile Map<Path, List<Simbolo>> porArchivo = Map.of();

    /** Vuelve a leer todos los archivos; si llega otra petición mientras tanto, esta se abandona. */
    public void reconstruir(List<Path> archivos) {
        int miGeneracion = generacion.incrementAndGet();
        List<Path> lista = List.copyOf(archivos);
        hilo.execute(() -> {
            Map<Path, List<Simbolo>> nuevo = new HashMap<>();
            for (Path archivo : lista) {
                if (generacion.get() != miGeneracion) {
                    return;
                }
                if (nuevo.size() >= MAXIMO_ARCHIVOS) {
                    break;
                }
                List<Simbolo> simbolos = leer(archivo);
                if (!simbolos.isEmpty()) {
                    nuevo.put(archivo, simbolos);
                }
            }
            if (generacion.get() == miGeneracion) {
                porArchivo = nuevo;
            }
        });
    }

    /** Un archivo recién guardado o abierto: se cambia solo su parte. */
    public void actualizar(Path archivo, Lenguaje lenguaje, CharSequence texto) {
        if (archivo == null) {
            return;
        }
        Map<Path, List<Simbolo>> copia = new HashMap<>(porArchivo);
        List<Simbolo> simbolos = Simbolos.extraer(texto, lenguaje);
        if (simbolos.isEmpty()) {
            copia.remove(archivo);
        } else {
            copia.put(archivo, simbolos);
        }
        porArchivo = copia;
    }

    public void vaciar() {
        generacion.incrementAndGet();
        porArchivo = Map.of();
    }

    public int archivos() {
        return porArchivo.size();
    }

    /** Dónde se define ese nombre, primero los archivos del mismo tipo que {@code preferido}. */
    public List<Ubicacion> definiciones(String nombre, Lenguaje preferido) {
        List<Ubicacion> salida = new ArrayList<>();
        for (Map.Entry<Path, List<Simbolo>> e : porArchivo.entrySet()) {
            for (Simbolo s : Simbolos.buscar(e.getValue(), nombre)) {
                salida.add(new Ubicacion(e.getKey(), s));
            }
        }
        salida.sort(Comparator
                .comparingInt((Ubicacion u) -> mismaFamilia(u.ruta(), preferido) ? 0 : 1)
                .thenComparing(u -> u.ruta().toString())
                .thenComparingInt(u -> u.simbolo().linea()));
        return salida;
    }

    /** Símbolos cuyo nombre se parece a la consulta, los mejores primero. */
    public List<Ubicacion> buscar(String consulta, int limite) {
        record Puntuada(Ubicacion ubicacion, int puntaje) {
        }
        List<Puntuada> candidatas = new ArrayList<>();
        for (Map.Entry<Path, List<Simbolo>> e : porArchivo.entrySet()) {
            for (Simbolo s : e.getValue()) {
                if (s.tipo().equals("sección") || s.tipo().equals("selector") || s.tipo().equals("clave")) {
                    continue;
                }
                int puntaje = BusquedaDifusa.puntaje(s.nombre(), consulta);
                if (puntaje > 0) {
                    candidatas.add(new Puntuada(new Ubicacion(e.getKey(), s), puntaje));
                }
            }
        }
        candidatas.sort(Comparator.comparingInt(Puntuada::puntaje).reversed()
                .thenComparing(p -> p.ubicacion().simbolo().nombre())
                .thenComparing(p -> p.ubicacion().ruta().toString()));
        return candidatas.stream().limit(limite).map(Puntuada::ubicacion).toList();
    }

    private static boolean mismaFamilia(Path ruta, Lenguaje preferido) {
        if (preferido == null) {
            return false;
        }
        Lenguaje otro = Lenguaje.porNombre(ruta.getFileName().toString());
        return otro == preferido || familia(otro) == familia(preferido);
    }

    private static int familia(Lenguaje l) {
        return switch (l) {
            case JAVASCRIPT, JSX, TYPESCRIPT, TSX, VUE, SVELTE -> 1;
            case CSS, SASS, LESS -> 2;
            default -> 100 + l.ordinal();
        };
    }

    private static List<Simbolo> leer(Path archivo) {
        Lenguaje lenguaje = Lenguaje.porNombre(archivo.getFileName().toString());
        if (lenguaje == Lenguaje.TEXTO || lenguaje == Lenguaje.JSON || lenguaje == Lenguaje.ENTORNO
                || IndiceProyecto.omitirEnPaleta(archivo)) {
            return List.of();
        }
        try {
            if (Files.size(archivo) > MAXIMO_BYTES) {
                return List.of();
            }
            TextoArchivo leido = TextoArchivo.leer(Files.readAllBytes(archivo));
            return leido.binario ? List.of() : Simbolos.extraer(leido.texto, lenguaje);
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }
}
