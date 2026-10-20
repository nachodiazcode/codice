package codice.complementos;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** codice.properties de un complemento. Solo declara texto: nombre, descripción y plantillas. */
public final class Manifiesto {
    /** Las únicas acciones que un complemento puede pedir: ya viajan dentro de Códice, no se descargan. */
    static final java.util.Set<String> ACCIONES = java.util.Set.of("github.descargar", "radar.analizar");

    public final String nombre;
    public final String version;
    public final String descripcion;
    public final String accion;
    public final List<Plantilla> plantillas;

    public record Plantilla(String archivo, String titulo) {
    }

    private Manifiesto(String nombre, String version, String descripcion, String accion, List<Plantilla> plantillas) {
        this.nombre = nombre;
        this.version = version;
        this.descripcion = descripcion;
        this.accion = accion;
        this.plantillas = plantillas;
    }

    public static Manifiesto leer(Path archivo) throws IOException {
        Properties propiedades = new Properties();
        try (Reader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            propiedades.load(lector);
        }
        String nombre = propiedades.getProperty("nombre", archivo.getParent() == null
                ? "Complemento" : archivo.getParent().getFileName().toString());
        String version = propiedades.getProperty("version", "1");
        String descripcion = propiedades.getProperty("descripcion", "");
        String accion = propiedades.getProperty("accion", "").trim();
        if (!accion.isEmpty() && !ACCIONES.contains(accion)) {
            accion = "";
        }
        List<Plantilla> plantillas = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            String valor = propiedades.getProperty("plantilla." + i);
            if (valor == null || valor.isBlank()) {
                continue;
            }
            int barra = valor.indexOf('|');
            if (barra <= 0 || barra == valor.length() - 1) {
                continue;
            }
            String relativo = valor.substring(0, barra).trim();
            String titulo = valor.substring(barra + 1).trim();
            if (!rutaDePlantillaValida(relativo) || titulo.isBlank()) {
                continue;
            }
            plantillas.add(new Plantilla(relativo, titulo));
        }
        return new Manifiesto(nombre.trim(), version.trim(), descripcion.trim(), accion, List.copyOf(plantillas));
    }

    static boolean rutaDePlantillaValida(String relativa) {
        if (relativa.isBlank() || relativa.startsWith("/") || relativa.startsWith("\\")) {
            return false;
        }
        for (String parte : relativa.replace('\\', '/').split("/")) {
            if (parte.isEmpty() || parte.equals(".") || parte.equals("..")) {
                return false;
            }
        }
        return true;
    }
}
