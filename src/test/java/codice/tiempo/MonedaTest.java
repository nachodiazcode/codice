package codice.tiempo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MonedaTest {
    @Test
    void escribeCadaMonedaComoSeLeeEnEspanol() {
        assertEquals("$ 59.600", Moneda.CLP.escribir(59_600));
        assertEquals("US$ 1.250", Moneda.USD.escribir(1_250));
        assertEquals("1.250 €", Moneda.EUR.escribir(1_250));
        assertEquals("-$ 3.000", Moneda.CLP.escribir(-3_000));
        assertEquals("US$ 0", Moneda.USD.escribir(0));
        assertEquals("$ 59.600", Finanzas.clp(59_600), "lo de antes sigue igual");
        assertEquals("1.250 €", Finanzas.dinero(1_250, Moneda.EUR));
    }

    @Test
    void reconoceLaMonedaGuardadaYCaeEnClp() {
        assertEquals(Moneda.USD, Moneda.de("usd"));
        assertEquals(Moneda.EUR, Moneda.de(" EUR "));
        assertEquals(Moneda.CLP, Moneda.de("ARS"));
        assertEquals(Moneda.CLP, Moneda.de(null));
        assertEquals(15.25, Moneda.CLP.retencionSugerida);
        assertEquals(0.0, Moneda.USD.retencionSugerida);
        assertTrue(Moneda.CLP.avisoRetencion.contains("sii.cl"));
    }

    @Test
    void laMonedaSeGuardaYLosDatosViejosQuedanEnClp(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("tiempo.json");
        Almacen a = Almacen.cargar(archivo);
        assertEquals(Moneda.CLP, a.config().moneda(), "sin elegir, CLP");
        a.config(a.config().conMoneda(Moneda.EUR));
        a.guardar();
        assertEquals(Moneda.EUR, Almacen.cargar(archivo).config().moneda());
        assertEquals(Moneda.CLP, new Almacen.Config(Pomodoro.Ajustes.ESTANDAR, 1, 0, true).moneda());
    }
}
