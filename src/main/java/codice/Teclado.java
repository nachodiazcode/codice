package codice;

import codice.comun.ArchivoSeguro;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import javax.swing.KeyStroke;

/**
 * Atajos personalizados y comandos propios. Se guardan en ~/.codice/atajos.properties,
 * un archivo de texto que también se puede editar a mano. Solo guarda lo que cambia.
 */
public final class Teclado {
    /** Un comando de Códice con su tecla de fábrica. */
    public record Orden(String id, String nombre, KeyStroke defecto, Runnable accion, List<KeyStroke> alternativas) {
        public Orden(String id, String nombre, KeyStroke defecto, Runnable accion) {
            this(id, nombre, defecto, accion, List.of());
        }

        public Orden {
            alternativas = List.copyOf(alternativas);
        }
    }

    /** Un comando que escribe quien usa Códice: corre en la consola, en la carpeta del proyecto. */
    public record Propio(String nombre, String comando, KeyStroke tecla) {
        public String id() {
            return "propio:" + nombre;
        }
    }

    private static final String NINGUNO = "ninguno";

    private final Path archivo;
    private final Map<String, KeyStroke> cambios = new LinkedHashMap<>();
    private final List<Propio> propios = new ArrayList<>();

    private Teclado(Path archivo) {
        this.archivo = archivo;
    }

    public static Teclado deUsuario() {
        return cargar(Path.of(System.getProperty("user.home"), ".codice", "atajos.properties"));
    }

    /** Sin archivo: para las pruebas de pantalla, que no deben tocar lo del usuario. */
    public static Teclado enMemoria() {
        return new Teclado(null);
    }

    public static Teclado cargar(Path archivo) {
        Teclado teclado = new Teclado(archivo);
        if (archivo == null || !Files.isRegularFile(archivo)) {
            return teclado;
        }
        Properties p = new Properties();
        try (Reader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            p.load(lector);
        } catch (IOException | IllegalArgumentException e) {
            return teclado;
        }
        for (String clave : p.stringPropertyNames()) {
            if (clave.startsWith("atajo.")) {
                String valor = p.getProperty(clave).trim();
                KeyStroke tecla = leer(valor);
                if (tecla != null || NINGUNO.equals(valor)) {
                    teclado.cambios.put(clave.substring("atajo.".length()), tecla);
                }
            }
        }
        for (int i = 1; i <= 200; i++) {
            String nombre = p.getProperty("propio." + i + ".nombre", "").trim();
            String comando = p.getProperty("propio." + i + ".comando", "").trim();
            if (!nombre.isEmpty() && !comando.isEmpty() && teclado.propio(nombre) == null) {
                teclado.propios.add(new Propio(nombre, comando, leer(p.getProperty("propio." + i + ".atajo", ""))));
            }
        }
        return teclado;
    }

    public KeyStroke tecla(Orden orden) {
        return cambios.containsKey(orden.id()) ? cambios.get(orden.id()) : orden.defecto();
    }

    /** Los alias de fábrica desaparecen al personalizar o quitar una orden. */
    public List<KeyStroke> teclas(Orden orden) {
        KeyStroke principal = tecla(orden);
        if (principal == null) {
            return List.of();
        }
        List<KeyStroke> teclas = new ArrayList<>();
        teclas.add(principal);
        if (!cambiado(orden)) {
            for (KeyStroke alternativa : orden.alternativas()) {
                if (!teclas.contains(alternativa)) {
                    teclas.add(alternativa);
                }
            }
        }
        return List.copyOf(teclas);
    }

    public boolean cambiado(Orden orden) {
        return cambios.containsKey(orden.id());
    }

    /** null quita el atajo. */
    public void cambiar(Orden orden, KeyStroke tecla) {
        if (igual(tecla, orden.defecto())) {
            cambios.remove(orden.id());
        } else {
            cambios.put(orden.id(), tecla);
        }
    }

    public void restablecer(Orden orden) {
        List<KeyStroke> reservadas = new ArrayList<>(orden.alternativas());
        if (orden.defecto() != null) {
            reservadas.add(orden.defecto());
        }
        for (Map.Entry<String, KeyStroke> cambio : cambios.entrySet()) {
            if (!cambio.getKey().equals(orden.id()) && reservadas.contains(cambio.getValue())) {
                cambio.setValue(null);
            }
        }
        liberarPropios(reservadas);
        cambios.remove(orden.id());
    }

    public void restablecerTodo() {
        cambios.clear();
    }

    public void restablecerTodo(List<Orden> ordenes) {
        List<KeyStroke> reservadas = new ArrayList<>();
        for (Orden orden : ordenes) {
            if (orden.defecto() != null) {
                reservadas.add(orden.defecto());
            }
            reservadas.addAll(orden.alternativas());
        }
        liberarPropios(reservadas);
        cambios.clear();
    }

    private void liberarPropios(List<KeyStroke> reservadas) {
        propios.replaceAll(p -> reservadas.contains(p.tecla()) ? new Propio(p.nombre(), p.comando(), null) : p);
    }

    public List<Propio> propios() {
        return List.copyOf(propios);
    }

    public Propio propio(String nombre) {
        for (Propio p : propios) {
            if (p.nombre().equalsIgnoreCase(nombre)) {
                return p;
            }
        }
        return null;
    }

    /** Agrega o reemplaza (por nombre) un comando propio. */
    public void guardarPropio(String nombreAnterior, Propio nuevo) {
        int lugar = -1;
        for (int i = 0; i < propios.size(); i++) {
            String n = propios.get(i).nombre();
            if (n.equalsIgnoreCase(nombreAnterior == null ? nuevo.nombre() : nombreAnterior)) {
                lugar = i;
                break;
            }
        }
        if (lugar >= 0) {
            propios.set(lugar, nuevo);
        } else {
            propios.add(nuevo);
        }
    }

    public void quitarPropio(String nombre) {
        propios.removeIf(p -> p.nombre().equalsIgnoreCase(nombre));
    }

    /** id de quien ya usa esa tecla, o null. Ignora al que se está editando. */
    public String quienUsa(KeyStroke tecla, List<Orden> ordenes, String excepto) {
        if (tecla == null) {
            return null;
        }
        for (Orden o : ordenes) {
            if (!o.id().equals(excepto) && teclas(o).contains(tecla)) {
                return o.id();
            }
        }
        for (Propio p : propios) {
            if (!p.id().equals(excepto) && tecla.equals(p.tecla())) {
                return p.id();
            }
        }
        return null;
    }

    public void guardar() throws IOException {
        if (archivo == null) {
            return;
        }
        Map<String, String> filas = new TreeMap<>();
        for (Map.Entry<String, KeyStroke> e : cambios.entrySet()) {
            filas.put("atajo." + e.getKey(), e.getValue() == null ? NINGUNO : escribir(e.getValue()));
        }
        Files.createDirectories(archivo.getParent());
        StringBuilder w = new StringBuilder();
        w.append("# Atajos de Códice. Formato: atajo.<id> = meta shift pressed K  (o \"ninguno\").\n");
        w.append("# meta es ⌘ en Mac; en Windows y Linux usa ctrl. Comandos propios: propio.N.nombre/comando/atajo.\n");
        for (Map.Entry<String, String> f : filas.entrySet()) {
            w.append(escapar(f.getKey()) + " = " + escapar(f.getValue()) + "\n");
        }
        for (int i = 0; i < propios.size(); i++) {
            Propio p = propios.get(i);
            w.append("\npropio." + (i + 1) + ".nombre = " + escapar(p.nombre()) + "\n");
            w.append("propio." + (i + 1) + ".comando = " + escapar(p.comando()) + "\n");
            w.append("propio." + (i + 1) + ".atajo = " + (p.tecla() == null ? "" : escribir(p.tecla())) + "\n");
        }
        ArchivoSeguro.escribir(archivo, w.toString());
    }

    public static String escribir(KeyStroke tecla) {
        return tecla == null ? "" : tecla.toString();
    }

    public static KeyStroke leer(String texto) {
        if (texto == null || texto.isBlank() || NINGUNO.equals(texto.trim())) {
            return null;
        }
        return KeyStroke.getKeyStroke(texto.trim());
    }

    private static boolean igual(KeyStroke a, KeyStroke b) {
        return a == null ? b == null : a.equals(b);
    }

    private static String escapar(String texto) {
        StringBuilder salida = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '\\' -> salida.append("\\\\");
                case '\n' -> salida.append("\\n");
                case '=', ':', '#', '!' -> salida.append('\\').append(c);
                default -> {
                    if (c > 0x7e) {
                        salida.append(String.format("\\u%04x", (int) c));
                    } else {
                        salida.append(c);
                    }
                }
            }
        }
        return salida.toString();
    }
}
