package codice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.swing.KeyStroke;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TecladoTest {
    private static final KeyStroke CMD_D = KeyStroke.getKeyStroke(KeyEvent.VK_D, InputEvent.META_DOWN_MASK);
    private static final KeyStroke CMD_K = KeyStroke.getKeyStroke(KeyEvent.VK_K,
            InputEvent.META_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
    private static final Teclado.Orden SIGUIENTE = new Teclado.Orden("edicion.siguiente", "Siguiente", CMD_D, () -> { });
    private static final Teclado.Orden BORRAR = new Teclado.Orden("edicion.borrarLinea", "Borrar línea", CMD_K, () -> { });

    @Test
    void sinArchivoUsaLasDeFabrica(@TempDir Path carpeta) {
        Teclado t = Teclado.cargar(carpeta.resolve("no-existe.properties"));
        assertEquals(CMD_D, t.tecla(SIGUIENTE));
        assertFalse(t.cambiado(SIGUIENTE));
    }

    @Test
    void guardaSoloLoCambiadoYLoVuelveALeer(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("atajos.properties");
        Teclado t = Teclado.cargar(archivo);
        KeyStroke nueva = KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.META_DOWN_MASK);
        t.cambiar(SIGUIENTE, nueva);
        t.cambiar(BORRAR, null);
        t.guardarPropio(null, new Teclado.Propio("Servidor = dev", "npm run dev # local", CMD_K));
        t.guardar();

        String texto = Files.readString(archivo);
        assertTrue(texto.contains("atajo.edicion.borrarLinea = ninguno"));

        Teclado leido = Teclado.cargar(archivo);
        assertEquals(nueva, leido.tecla(SIGUIENTE));
        assertNull(leido.tecla(BORRAR));
        Teclado.Propio propio = leido.propios().get(0);
        assertEquals("Servidor = dev", propio.nombre());
        assertEquals("npm run dev # local", propio.comando());
        assertEquals(CMD_K, propio.tecla());
    }

    @Test
    void volverALaDeFabricaNoQuedaComoCambio(@TempDir Path carpeta) {
        Teclado t = Teclado.cargar(carpeta.resolve("a.properties"));
        t.cambiar(SIGUIENTE, CMD_K);
        assertTrue(t.cambiado(SIGUIENTE));
        t.cambiar(SIGUIENTE, CMD_D);
        assertFalse(t.cambiado(SIGUIENTE));
    }

    @Test
    void avisaQuienYaUsaUnaTecla(@TempDir Path carpeta) {
        Teclado t = Teclado.cargar(carpeta.resolve("a.properties"));
        List<Teclado.Orden> ordenes = List.of(SIGUIENTE, BORRAR);
        assertEquals("edicion.borrarLinea", t.quienUsa(CMD_K, ordenes, "edicion.siguiente"));
        assertNull(t.quienUsa(CMD_K, ordenes, "edicion.borrarLinea"));
        t.guardarPropio(null, new Teclado.Propio("Pruebas", "npm test", KeyStroke.getKeyStroke("meta T")));
        assertEquals("propio:Pruebas", t.quienUsa(KeyStroke.getKeyStroke("meta T"), ordenes, null));
    }

    @Test
    void ignoraLineasRotas(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("atajos.properties");
        Files.writeString(archivo, "atajo.edicion.siguiente = esto no es una tecla\npropio.1.nombre = Sin comando\n");
        Teclado t = Teclado.cargar(archivo);
        assertEquals(CMD_D, t.tecla(SIGUIENTE));
        assertTrue(t.propios().isEmpty());
    }
}
