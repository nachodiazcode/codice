package codice.radar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.complementos.Catalogo;
import codice.complementos.Gestor;
import codice.complementos.Manifiesto;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RadarComplementoTest {
    @Test
    void elCatalogoTraeElRadarConSuAccion(@TempDir Path casa) throws Exception {
        Catalogo.Incluido radar = Catalogo.porId("radar");
        assertNotNull(radar);
        for (String archivo : radar.archivos()) {
            try (InputStream recurso = Catalogo.class.getResourceAsStream("/codice/complementos/radar/" + archivo)) {
                assertNotNull(recurso, archivo);
            }
        }
        Gestor gestor = new Gestor(casa.resolve("complementos"), casa.resolve("repos"));
        assertEquals(false, gestor.estaInstalado("radar"));
        gestor.instalarIncluido("radar");
        assertTrue(gestor.estaInstalado("radar"));
        Manifiesto manifiesto = Manifiesto.leer(casa.resolve("complementos/radar/codice.properties"));
        assertEquals("Radar de calidad", manifiesto.nombre);
        assertEquals("radar.analizar", manifiesto.accion);
        assertTrue(gestor.instalados().stream().anyMatch(i -> "radar.analizar".equals(i.manifiesto().accion)));
    }

    @Test
    void unComplementoNoPuedePedirCualquierAccion(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("codice.properties");
        Files.writeString(archivo, "nombre=Malo\naccion=sistema.ejecutar\n");
        assertEquals("", Manifiesto.leer(archivo).accion);
        Files.writeString(archivo, "nombre=Bueno\naccion=radar.analizar\n");
        assertEquals("radar.analizar", Manifiesto.leer(archivo).accion);
    }

    @Test
    void todasLasReglasTienenExplicacionParaAprender() {
        for (Regla regla : Regla.values()) {
            assertTrue(regla.titulo.length() > 8, regla.name());
            assertTrue(regla.porQue.length() > 40, regla.name());
            assertTrue(regla.comoArreglar.length() > 40, regla.name());
        }
    }
}
