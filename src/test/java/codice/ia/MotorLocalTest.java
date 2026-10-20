package codice.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MotorLocalTest {
    @Test
    void elJsonIdaYVueltaConservaTextosRaros() {
        Map<String, Object> pedido = Map.of("texto", "a \"b\"\n\tc\\ ñ \u0001", "lista", List.of("x", 2, true));
        Object vuelta = Json.leer(Json.escribir(pedido));
        assertEquals("a \"b\"\n\tc\\ ñ \u0001", ((Map<?, ?>) vuelta).get("texto"));
        assertEquals(List.of("x", 2.0, true), ((Map<?, ?>) vuelta).get("lista"));
    }

    @Test
    void aprendeDelArchivoYDeLoQueSeElige(@TempDir Path carpeta) throws Exception {
        MotorLocal motor = new MotorLocal(carpeta);
        motor.encender();
        motor.aprender("Python", carpeta.resolve("a.py"),
                "import numpy as np\nresultado = np.zeros(3)\nfor fila in resultado:\n    print(fila)\n");
        List<MotorLocal.Sugerencia> primeras = esperar(motor, "x = 1\nre");
        assumeTrue(motor.activo(), "Sin Python 3 en este equipo: " + motor.problema());
        assertEquals("resultado", primeras.get(0).palabra());
        assertTrue(primeras.get(0).nueva());

        motor.elegida("Python", "return", List.of("resultado"), "x = 1\n");
        motor.elegida("Python", "return", List.of("resultado"), "x = 1\n");
        List<MotorLocal.Sugerencia> despues = List.of();
        for (int i = 0; i < 50; i++) {
            despues = motor.sugerir("Python", "re", "x = 1\nre", List.of("return"));
            if (!despues.isEmpty() && despues.get(0).palabra().equals("return")) {
                break;
            }
            Thread.sleep(50);
        }
        assertEquals("return", despues.get(0).palabra());
        assertTrue(motor.estado().contains("Python: 1 archivos"));

        motor.apagar();
        assertTrue(Files.isRegularFile(carpeta.resolve("cerebro.json")));
    }

    private static List<MotorLocal.Sugerencia> esperar(MotorLocal motor, String antes) throws InterruptedException {
        for (int i = 0; i < 200; i++) {
            List<MotorLocal.Sugerencia> s = motor.sugerir("Python", "re", antes, List.of("return"));
            if (!s.isEmpty() && s.get(0).nueva()) {
                return s;
            }
            Thread.sleep(50);
        }
        return List.of();
    }
}
