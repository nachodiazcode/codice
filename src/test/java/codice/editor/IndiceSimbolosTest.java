package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.IndiceSimbolos.Ubicacion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IndiceSimbolosTest {
    @TempDir
    Path carpeta;

    private static void esperar(IndiceSimbolos indice, int archivos) throws Exception {
        for (int i = 0; i < 200 && indice.archivos() != archivos; i++) {
            Thread.sleep(25);
        }
        assertEquals(archivos, indice.archivos());
    }

    @Test
    void encuentraDefinicionesEnElProyectoYOrdenaPorFamilia() throws Exception {
        Path js = Files.writeString(carpeta.resolve("app.js"), "function cargar() {}\nclass Servicio {}\n");
        Path ts = Files.writeString(carpeta.resolve("tipos.ts"), "export class Servicio {}\n");
        Path py = Files.writeString(carpeta.resolve("otro.py"), "class Servicio:\n    pass\n");
        Files.writeString(carpeta.resolve("notas.txt"), "class Servicio {}");
        IndiceSimbolos indice = new IndiceSimbolos();
        indice.reconstruir(List.of(js, ts, py, carpeta.resolve("notas.txt")));
        esperar(indice, 3);

        List<Ubicacion> desdePython = indice.definiciones("Servicio", Lenguaje.PYTHON);
        assertEquals(3, desdePython.size());
        assertEquals(py, desdePython.get(0).ruta());

        List<Ubicacion> desdeJs = indice.definiciones("Servicio", Lenguaje.JAVASCRIPT);
        assertTrue(desdeJs.get(0).ruta().equals(js) || desdeJs.get(0).ruta().equals(ts));
        assertTrue(indice.definiciones("NoExiste", null).isEmpty());
    }

    @Test
    void actualizarCambiaSoloUnArchivo() throws Exception {
        Path a = Files.writeString(carpeta.resolve("a.js"), "function uno() {}\n");
        IndiceSimbolos indice = new IndiceSimbolos();
        indice.reconstruir(List.of(a));
        esperar(indice, 1);
        indice.actualizar(a, Lenguaje.JAVASCRIPT, "function dos() {}\n");
        assertTrue(indice.definiciones("uno", null).isEmpty());
        assertEquals(1, indice.definiciones("dos", null).size());
        indice.actualizar(a, Lenguaje.JAVASCRIPT, "");
        assertEquals(0, indice.archivos());
    }

    @Test
    void buscarPuntuaYSaltaSeccionesYSelectores() throws Exception {
        Path css = Files.writeString(carpeta.resolve("e.css"), ".servicio {\n}\n");
        Path js = Files.writeString(carpeta.resolve("s.js"), "function servir() {}\nfunction zzz() {}\n");
        IndiceSimbolos indice = new IndiceSimbolos();
        indice.reconstruir(List.of(css, js));
        esperar(indice, 2);
        List<Ubicacion> r = indice.buscar("serv", 10);
        assertEquals(1, r.size());
        assertEquals("servir", r.get(0).simbolo().nombre());
    }

    @Test
    void ignoraArchivosGrandesYReconstruirAbandonaLoAnterior() throws Exception {
        Path grande = carpeta.resolve("grande.js");
        Files.writeString(grande, "function enorme() {}\n" + "// x\n".repeat(300_000));
        assertTrue(Files.size(grande) > IndiceSimbolos.MAXIMO_BYTES);
        Path chico = Files.writeString(carpeta.resolve("chico.js"), "function chico() {}\n");
        IndiceSimbolos indice = new IndiceSimbolos();
        indice.reconstruir(List.of(grande, chico));
        esperar(indice, 1);
        assertEquals(1, indice.definiciones("chico", null).size());
        indice.vaciar();
        assertEquals(0, indice.archivos());
    }
}
