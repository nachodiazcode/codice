package codice.complementos;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Instala, quita y lee complementos. No ejecuta código bajado de internet. */
public final class Gestor {
    public enum Clase { COMPLEMENTO, PROYECTO }

    public record Resultado(Clase clase, Path ruta, Manifiesto manifiesto) {
    }

    public record Instalado(String id, Path carpeta, Manifiesto manifiesto, boolean incluido) {
    }

    public record PlantillaLista(String titulo, String nombreArchivo, Path archivo) {
    }

    private final Path complementos;
    private final Path repositorios;

    public Gestor(Path complementos, Path repositorios) {
        this.complementos = complementos;
        this.repositorios = repositorios;
    }

    public static Gestor enCasa() {
        Path casa = Path.of(System.getProperty("user.home"), ".codice");
        return new Gestor(casa.resolve("complementos"), Path.of(System.getProperty("user.home"), "Códice", "repositorios"));
    }

    public boolean estaInstalado(String id) {
        return Files.isRegularFile(complementos.resolve(id).resolve("codice.properties"));
    }

    public List<Instalado> instalados() {
        List<Instalado> salida = new ArrayList<>();
        if (!Files.isDirectory(complementos)) {
            return salida;
        }
        try (Stream<Path> hijos = Files.list(complementos)) {
            hijos.filter(Files::isDirectory).sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .forEach(carpeta -> {
                        Path manifiesto = carpeta.resolve("codice.properties");
                        if (!Files.isRegularFile(manifiesto)) {
                            return;
                        }
                        try {
                            String id = carpeta.getFileName().toString();
                            salida.add(new Instalado(id, carpeta, Manifiesto.leer(manifiesto),
                                    Catalogo.porId(id) != null));
                        } catch (IOException ignored) {
                            // Un complemento ilegible no se muestra.
                        }
                    });
        } catch (IOException ignored) {
            return salida;
        }
        return salida;
    }

    public List<PlantillaLista> plantillas() {
        List<PlantillaLista> salida = new ArrayList<>();
        for (Instalado instalado : instalados()) {
            for (Manifiesto.Plantilla plantilla : instalado.manifiesto().plantillas) {
                Path archivo = instalado.carpeta().resolve(plantilla.archivo()).normalize();
                if (archivo.startsWith(instalado.carpeta()) && Files.isRegularFile(archivo)) {
                    salida.add(new PlantillaLista(plantilla.titulo(), archivo.getFileName().toString(), archivo));
                }
            }
        }
        return salida;
    }

    public void instalarIncluido(String id) throws IOException {
        Catalogo.Incluido incluido = Catalogo.porId(id);
        if (incluido == null) {
            throw new IOException("Ese complemento no viene con Códice.");
        }
        Path destino = complementos.resolve(id);
        borrar(destino);
        Files.createDirectories(destino);
        for (String archivo : incluido.archivos()) {
            String recurso = "/codice/complementos/" + id + "/" + archivo;
            try (InputStream entrada = Gestor.class.getResourceAsStream(recurso)) {
                if (entrada == null) {
                    throw new IOException("Falta el archivo " + archivo);
                }
                Path salida = destino.resolve(archivo);
                if (salida.getParent() != null) {
                    Files.createDirectories(salida.getParent());
                }
                Files.copy(entrada, salida, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    public void quitar(String id) throws IOException {
        if (!Origen.segmentoValido(id) || id.contains("..")) {
            throw new IOException("No se puede quitar ese complemento.");
        }
        Path destino = complementos.resolve(id).normalize();
        if (!destino.startsWith(complementos.toAbsolutePath().normalize())) {
            throw new IOException("No se puede quitar ese complemento.");
        }
        borrar(destino);
    }

    public Resultado descargar(String texto) throws IOException {
        Origen origen = Origen.parsear(texto);
        Path temporal = Files.createTempDirectory("codice-bajada");
        try {
            Path zip = temporal.resolve("paquete.zip");
            Descarga.bajar(origen.archivos(), zip);
            return instalarZip(zip, origen);
        } finally {
            borrar(temporal);
        }
    }

    public Resultado instalarZip(Path zip, Origen origen) throws IOException {
        Path temporal = Files.createTempDirectory("codice-zip");
        try {
            Path extraido = temporal.resolve("extraido");
            ZipSeguro.extraer(zip, extraido, 80L * 1000L * 1000L, 4000);
            Path manifiesto = ZipSeguro.buscarManifiesto(extraido);
            if (manifiesto != null) {
                Path destino = complementos.resolve(origen.id);
                copiarReemplazando(manifiesto.getParent(), destino);
                return new Resultado(Clase.COMPLEMENTO, destino,
                        Manifiesto.leer(destino.resolve("codice.properties")));
            }
            Path destino = repositorios.resolve(origen.id);
            copiarReemplazando(ZipSeguro.carpetaUnica(extraido), destino);
            return new Resultado(Clase.PROYECTO, destino, null);
        } finally {
            borrar(temporal);
        }
    }

    private static void copiarReemplazando(Path origen, Path destino) throws IOException {
        borrar(destino);
        Files.createDirectories(destino.getParent());
        copiarArbol(origen, destino);
    }

    private static void copiarArbol(Path origen, Path destino) throws IOException {
        try (Stream<Path> walk = Files.walk(origen)) {
            for (Path ruta : walk.toList()) {
                Path relativo = origen.relativize(ruta);
                Path salida = destino.resolve(relativo);
                if (Files.isDirectory(ruta)) {
                    Files.createDirectories(salida);
                } else {
                    if (salida.getParent() != null) {
                        Files.createDirectories(salida.getParent());
                    }
                    Files.copy(ruta, salida, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    static void borrar(Path raiz) throws IOException {
        if (raiz == null || !Files.exists(raiz)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(raiz)) {
            List<Path> rutas = walk.sorted(Comparator.reverseOrder()).toList();
            for (Path ruta : rutas) {
                Files.deleteIfExists(ruta);
            }
        }
    }
}
