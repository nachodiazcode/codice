package codice.complementos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComplementoTest {
    @Test
    void reconoceGitHubGitLabYUnZip() {
        Origen github = Origen.parsear("https://github.com/vuejs/core.git");
        assertEquals(Origen.Tipo.GITHUB, github.tipo);
        assertEquals("vuejs", github.usuario);
        assertEquals("core", github.repo);
        assertTrue(github.archivos().get(0).endsWith("/archive/refs/heads/main.zip"));

        Origen corto = Origen.parsear("acme/demo");
        assertEquals("acme-demo", corto.id);

        Origen gitlab = Origen.parsear("https://gitlab.com/grupo/sub/app");
        assertEquals(Origen.Tipo.GITLAB, gitlab.tipo);
        assertEquals("grupo/sub/app", gitlab.ruta);
        assertEquals("app", gitlab.repo);

        Origen zip = Origen.parsear("https://ejemplo.com/paquetes/tema.zip");
        assertEquals(Origen.Tipo.ZIP, zip.tipo);
        assertEquals("https://ejemplo.com/paquetes/tema.zip", zip.urlZip);

        assertThrows(IllegalArgumentException.class, () -> Origen.parsear("http://github.com/a/b"));
        assertThrows(IllegalArgumentException.class, () -> Origen.parsear("file:///tmp/a.zip"));
        assertThrows(IllegalArgumentException.class, () -> Origen.parsear("../etc/passwd"));
    }

    @Test
    void instalaUnComplementoYAbreUnRepositorio(@TempDir Path dir) throws Exception {
        Gestor gestor = new Gestor(dir.resolve("comp"), dir.resolve("repos"));
        Gestor.Resultado complemento = gestor.instalarZip(zip(dir.resolve("paquete.zip"), true),
                Origen.parsear("acme/demo"));
        assertEquals(Gestor.Clase.COMPLEMENTO, complemento.clase());
        assertEquals("Demo", complemento.manifiesto().nombre);
        assertEquals("nota.txt", complemento.manifiesto().plantillas.get(0).archivo());
        assertTrue(Files.exists(dir.resolve("comp/acme-demo/nota.txt")));

        Gestor.Resultado proyecto = gestor.instalarZip(zip(dir.resolve("repo.zip"), false),
                Origen.parsear("acme/hola"));
        assertEquals(Gestor.Clase.PROYECTO, proyecto.clase());
        assertTrue(Files.exists(dir.resolve("repos/acme-hola/src/Main.java")));
        assertFalse(Files.exists(dir.resolve("repos/acme-hola/hola-main")));
    }

    @Test
    void unZipNoPuedeSalirDeSuCarpeta(@TempDir Path dir) throws Exception {
        Path zip = dir.resolve("malo.zip");
        try (ZipOutputStream salida = new ZipOutputStream(Files.newOutputStream(zip))) {
            salida.putNextEntry(new ZipEntry("../secreto.txt"));
            salida.write("no".getBytes(StandardCharsets.UTF_8));
            salida.closeEntry();
        }
        assertThrows(IOException.class, () -> ZipSeguro.extraer(zip, dir.resolve("extraido"), 100000, 10));
        assertFalse(Files.exists(dir.resolve("secreto.txt")));
    }

    @Test
    void ignoraAccionesYPlantillasPeligrosas(@TempDir Path dir) throws Exception {
        Path manifiesto = dir.resolve("codice.properties");
        Files.writeString(manifiesto, """
                nombre=X
                accion=shell.ejecutar
                plantilla.1=../fuera.txt|Malo
                """);
        Manifiesto leido = Manifiesto.leer(manifiesto);
        assertEquals("", leido.accion);
        assertTrue(leido.plantillas.isEmpty());
    }

    @Test
    void instalaLasPlantillasDeReact(@TempDir Path dir) throws Exception {
        Gestor gestor = new Gestor(dir.resolve("comp"), dir.resolve("repos"));
        gestor.instalarIncluido("react");
        assertTrue(gestor.estaInstalado("react"));
        assertEquals(2, gestor.plantillas().size());
        gestor.quitar("react");
        assertFalse(gestor.estaInstalado("react"));
    }

    @Test
    void laCopiaSeDetieneAlPasarElTope() {
        byte[] datos = new byte[100];
        assertThrows(IOException.class, () -> Descarga.copiar(
                new ByteArrayInputStream(datos), OutputStream.nullOutputStream(), 40));
    }

    private static Path zip(Path destino, boolean conManifiesto) throws IOException {
        try (ZipOutputStream salida = new ZipOutputStream(Files.newOutputStream(destino))) {
            if (conManifiesto) {
                entrada(salida, "demo-main/codice.properties",
                        "nombre=Demo\ndescripcion=Hola\nplantilla.1=nota.txt|Nota\n");
                entrada(salida, "demo-main/nota.txt", "hola\n");
            } else {
                entrada(salida, "hola-main/src/Main.java", "class Main {}\n");
            }
        }
        return destino;
    }

    private static void entrada(ZipOutputStream salida, String nombre, String texto) throws IOException {
        salida.putNextEntry(new ZipEntry(nombre));
        salida.write(texto.getBytes(StandardCharsets.UTF_8));
        salida.closeEntry();
    }
}
