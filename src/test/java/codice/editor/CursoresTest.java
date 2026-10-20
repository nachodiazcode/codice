package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import codice.editor.Cursores.Direccion;
import codice.editor.Cursores.Edicion;
import codice.editor.Cursores.Resultado;
import codice.editor.Cursores.Sel;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CursoresTest {
    /** Aplica el resultado como lo hace el editor: de atrás hacia delante. */
    private static String aplicar(String texto, Resultado r) {
        StringBuilder sb = new StringBuilder(texto);
        List<Edicion> orden = new ArrayList<>(r.ediciones());
        for (int i = orden.size() - 1; i >= 0; i--) {
            Edicion e = orden.get(i);
            sb.replace(e.inicio(), e.fin(), e.texto());
        }
        return sb.toString();
    }

    @Test
    void escribirEnVariosCursoresDesplazaLosPosteriores() {
        String texto = "a\nb\nc";
        Resultado r = Cursores.reemplazar(texto,
                List.of(Sel.cursor(1), Sel.cursor(3), Sel.cursor(5)), s -> "XY");
        assertEquals("aXY\nbXY\ncXY", aplicar(texto, r));
        assertEquals(List.of(Sel.cursor(3), Sel.cursor(7), Sel.cursor(11)), r.selecciones());
    }

    @Test
    void escribirSobreSeleccionesLasSustituye() {
        String texto = "foo bar foo";
        Resultado r = Cursores.reemplazar(texto, List.of(new Sel(0, 3), new Sel(8, 11)), s -> "x");
        assertEquals("x bar x", aplicar(texto, r));
        assertEquals(List.of(Sel.cursor(1), Sel.cursor(7)), r.selecciones());
    }

    @Test
    void retrocesoBorraUnCaracterEnCadaCursor() {
        String texto = "ab\ncd";
        Resultado r = Cursores.borrar(texto, List.of(Sel.cursor(2), Sel.cursor(5)), true);
        assertEquals("a\nc", aplicar(texto, r));
        assertEquals(List.of(Sel.cursor(1), Sel.cursor(3)), r.selecciones());
    }

    @Test
    void suprimirBorraElSiguienteYRespetaElFinal() {
        String texto = "ab";
        Resultado r = Cursores.borrar(texto, List.of(Sel.cursor(0), Sel.cursor(2)), false);
        assertEquals("b", aplicar(texto, r));
        assertEquals(List.of(Sel.cursor(0), Sel.cursor(1)), r.selecciones());
    }

    @Test
    void borrarJuntaRangosQueSePisan() {
        String texto = "abcdef";
        // Selección [1,3) y cursor en 3 con retroceso: el cursor borra [2,3), que ya está dentro.
        Resultado r = Cursores.borrar(texto, List.of(new Sel(1, 3), Sel.cursor(3)), true);
        assertEquals("adef", aplicar(texto, r));
        assertEquals(1, r.selecciones().size());
        assertEquals(Sel.cursor(1), r.selecciones().get(0));
    }

    @Test
    void retrocesoNoPartePares() {
        String texto = "a😀";
        Resultado r = Cursores.borrar(texto, List.of(Sel.cursor(3)), true);
        assertEquals("a", aplicar(texto, r));
    }

    @Test
    void dosCursoresEnElMismoSitioSeFunden() {
        assertEquals(List.of(Sel.cursor(2)), Cursores.normalizar(List.of(Sel.cursor(2), Sel.cursor(2))));
    }

    @Test
    void sumarSiguienteEligeLaPalabraYLuegoLasIguales() {
        String texto = "foo bar foo baz foo";
        List<Sel> uno = Cursores.sumarSiguiente(texto, List.of(Sel.cursor(1)));
        assertEquals(List.of(new Sel(0, 3)), uno);
        List<Sel> dos = Cursores.sumarSiguiente(texto, uno);
        assertEquals(List.of(new Sel(0, 3), new Sel(8, 11)), dos);
        List<Sel> tres = Cursores.sumarSiguiente(texto, dos);
        assertEquals(List.of(new Sel(0, 3), new Sel(8, 11), new Sel(16, 19)), tres);
        // Ya no quedan: devuelve lo mismo.
        assertEquals(tres, Cursores.sumarSiguiente(texto, tres));
    }

    @Test
    void sumarSiguienteDaLaVuelta() {
        String texto = "foo bar foo";
        List<Sel> inicial = List.of(new Sel(8, 11));
        assertEquals(List.of(new Sel(8, 11), new Sel(0, 3)), Cursores.sumarSiguiente(texto, inicial));
    }

    @Test
    void sumarSiguienteSinOtraCoincidenciaNoCambiaNada() {
        List<Sel> inicial = List.of(new Sel(0, 3));
        assertSame(inicial, Cursores.sumarSiguiente("foo bar", inicial));
    }

    @Test
    void todasLasIgualesSeleccionaCadaCoincidencia() {
        String texto = "x = 1; x = x + 1";
        List<Sel> todas = Cursores.todasIguales(texto, List.of(Sel.cursor(0)));
        assertEquals(List.of(new Sel(0, 1), new Sel(7, 8), new Sel(11, 12)), todas);
    }

    @Test
    void cursorAbajoYArribaMantienenLaColumna() {
        String texto = "abcd\nef\nghijk";
        List<Sel> abajo = Cursores.sumarEnLinea(texto, List.of(Sel.cursor(3)), false);
        assertEquals(List.of(Sel.cursor(3), Sel.cursor(7)), abajo); // línea corta: al final
        List<Sel> mas = Cursores.sumarEnLinea(texto, abajo, false);
        assertEquals(3, mas.size());
        assertEquals(Sel.cursor(11), mas.get(2)); // columna 2 de la línea 3
        List<Sel> arriba = Cursores.sumarEnLinea(texto, List.of(Sel.cursor(10)), true);
        assertEquals(List.of(Sel.cursor(10), Sel.cursor(7)), arriba);
    }

    @Test
    void cursorEnElBordeNoSeRepite() {
        List<Sel> unico = List.of(Sel.cursor(2));
        assertSame(unico, Cursores.sumarEnLinea("ab", unico, true));
        assertSame(unico, Cursores.sumarEnLinea("ab", unico, false));
    }

    @Test
    void moverAvanzaTodosYExtiende() {
        String texto = "ab\ncd";
        assertEquals(List.of(Sel.cursor(1), Sel.cursor(4)),
                Cursores.mover(texto, List.of(Sel.cursor(0), Sel.cursor(3)), Direccion.DERECHA, false));
        assertEquals(List.of(new Sel(0, 1), new Sel(3, 4)),
                Cursores.mover(texto, List.of(Sel.cursor(0), Sel.cursor(3)), Direccion.DERECHA, true));
        assertEquals(List.of(Sel.cursor(0), Sel.cursor(3)),
                Cursores.mover(texto, List.of(Sel.cursor(2), Sel.cursor(5)), Direccion.INICIO, false));
        assertEquals(List.of(Sel.cursor(2), Sel.cursor(5)),
                Cursores.mover(texto, List.of(Sel.cursor(0), Sel.cursor(3)), Direccion.FIN, false));
    }

    @Test
    void moverConSeleccionColapsaAlBorde() {
        assertEquals(List.of(Sel.cursor(1)),
                Cursores.mover("abcdef", List.of(new Sel(4, 1)), Direccion.IZQUIERDA, false));
        assertEquals(List.of(Sel.cursor(4)),
                Cursores.mover("abcdef", List.of(new Sel(1, 4)), Direccion.DERECHA, false));
    }

    @Test
    void moverVerticalRespetaLineasCortas() {
        String texto = "abcdef\nx\nabcdef";
        List<Sel> abajo = Cursores.mover(texto, List.of(Sel.cursor(5)), Direccion.ABAJO, false);
        assertEquals(List.of(Sel.cursor(8)), abajo);
    }

    @Test
    void alFinalDeCadaLineaPonUnCursorPorLinea() {
        String texto = "ab\ncd\nef";
        List<Sel> r = Cursores.alFinalDeCadaLinea(texto, List.of(new Sel(0, 8)));
        assertEquals(List.of(Sel.cursor(2), Sel.cursor(5), Sel.cursor(8)), r);
        // Si la selección acaba justo al inicio de una línea, esa línea no cuenta.
        assertEquals(List.of(Sel.cursor(2), Sel.cursor(5)),
                Cursores.alFinalDeCadaLinea(texto, List.of(new Sel(0, 6))));
    }

    @Test
    void repartirUnaLineaPorCursorOElMismoTextoEnTodos() {
        assertEquals(List.of("a", "b", "c"), Cursores.repartir("a\nb\nc", 3));
        assertEquals(List.of("a", "b"), Cursores.repartir("a\nb\n", 2));
        assertEquals(List.of("x", "x", "x"), Cursores.repartir("x", 3));
        assertEquals(List.of("a\nb\nc", "a\nb\nc"), Cursores.repartir("a\nb\nc", 2));
    }

    @Test
    void copiarUneLoSeleccionado() {
        assertEquals("foo\nfoo", Cursores.copiar("foo bar foo", List.of(new Sel(0, 3), Sel.cursor(5), new Sel(8, 11))));
    }

    @Test
    void sangriaDeLaLineaHastaElCursor() {
        assertEquals("    ", Cursores.sangria("    x = 1", 7));
        assertEquals("  ", Cursores.sangria("    x", 2));
    }

    @Test
    void indiceDeFuncionaSobreCualquierSecuencia() {
        StringBuilder sb = new StringBuilder("hola mundo hola");
        assertEquals(11, Cursores.indiceDe(sb, "hola", 1));
        assertEquals(-1, Cursores.indiceDe(sb, "adios", 0));
    }
}
