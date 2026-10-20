package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Vocabulario.Opcion;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContextualTest {
    private static List<Opcion> sugerir(Lenguaje l, String texto, String prefijo) {
        return Contextual.sugerir(l, prefijo, texto + prefijo);
    }

    private static List<String> titulos(List<Opcion> opciones) {
        return opciones.stream().map(Opcion::titulo).toList();
    }

    @Test
    void cssSugierePropiedadesDentroDeUnaRegla() {
        List<Opcion> r = sugerir(Lenguaje.CSS, ".a {\n  ", "back");
        assertTrue(titulos(r).contains("background-color"));
        assertEquals("propiedad", r.get(0).detalle());
        assertEquals("background: ${cursor};", r.get(0).insercion());
        assertTrue(titulos(sugerir(Lenguaje.CSS, ".a { color: red;\n  ", "font-s")).contains("font-size"));
    }

    @Test
    void cssSugiereLosValoresDeLaPropiedad() {
        assertEquals(List.of("flex"), titulos(sugerir(Lenguaje.CSS, ".a { display: ", "fl")));
        assertTrue(titulos(sugerir(Lenguaje.CSS, ".a { display: ", "in")).containsAll(List.of("inline", "inline-block")));
        assertTrue(titulos(sugerir(Lenguaje.CSS, ".a { justify-content: ", "sp")).contains("space-between"));
        assertTrue(titulos(sugerir(Lenguaje.CSS, ".a { margin: ", "in")).contains("inherit"));
        assertEquals("valor de display", sugerir(Lenguaje.CSS, ".a { display: ", "fl").get(0).detalle());
    }

    @Test
    void cssFueraDeUnaReglaOConSelectoresNoSugiere() {
        assertNull(sugerir(Lenguaje.CSS, "", "bod"));
        assertNull(sugerir(Lenguaje.SASS, ".a {\n  &:hover", "xy"));
    }

    @Test
    void htmlSugiereEtiquetasTrasMenorQue() {
        List<Opcion> r = sugerir(Lenguaje.HTML, "<body>\n  <", "di");
        assertEquals("div", r.get(0).titulo());
        assertEquals("div>${cursor}</div>", r.get(0).insercion());
        assertEquals("img src=\"${cursor}\" alt=\"\">", sugerir(Lenguaje.HTML, "<", "im").get(0).insercion());
        assertNull(sugerir(Lenguaje.HTML, "<p>hola ", "di"));
        assertNull(sugerir(Lenguaje.HTML, "<p>hola</p>\n", "di"));
    }

    @Test
    void htmlSugiereAtributosDeLaEtiqueta() {
        List<Opcion> r = sugerir(Lenguaje.HTML, "<a ", "hr");
        assertEquals("href", r.get(0).titulo());
        assertEquals("href=\"${cursor}\"", r.get(0).insercion());
        assertEquals("atributo de a", r.get(0).detalle());
        assertEquals("disabled", sugerir(Lenguaje.HTML, "<button type=\"button\" ", "dis").get(0).insercion());
        assertTrue(titulos(sugerir(Lenguaje.HTML, "<div ", "cl")).contains("class"));
        assertTrue(titulos(sugerir(Lenguaje.HTML, "<input ", "pla")).contains("placeholder"));
    }

    @Test
    void htmlNoRepiteUnAtributoYCallaDentroDeSusComillas() {
        assertFalse(titulos(sugerir(Lenguaje.HTML, "<a href=\"x\" ", "hr")).contains("href"));
        assertEquals(List.of(), sugerir(Lenguaje.HTML, "<a href=\"un valor ", "hr"));
    }

    @Test
    void vueYSvelteTraenSusDirectivas() {
        assertTrue(titulos(sugerir(Lenguaje.VUE, "<div ", "v-")).contains("v-model"));
        assertEquals("v-model=\"${cursor}\"", sugerir(Lenguaje.VUE, "<input ", "v-mo").get(0).insercion());
        assertEquals("bind:value={${cursor}}", sugerir(Lenguaje.SVELTE, "<input ", "bind:v").get(0).insercion());
    }

    @Test
    void jsxSugiereAtributosDeReact() {
        List<Opcion> r = sugerir(Lenguaje.JSX, "return <button ", "onC");
        assertEquals("onClick", r.get(0).titulo());
        assertEquals("onClick={${cursor}}", r.get(0).insercion());
        assertEquals("className=\"${cursor}\"", sugerir(Lenguaje.TSX, "<div ", "cla").get(0).insercion());
        assertNull(sugerir(Lenguaje.JSX, "const a = b < c; ", "onC"));
    }

    @Test
    void tras_un_punto_van_los_metodos() {
        List<Opcion> r = sugerir(Lenguaje.JAVASCRIPT, "const x = lista.", "ma");
        assertEquals("map", r.get(0).titulo());
        assertEquals("map((${elemento}) => ${cursor})", r.get(0).insercion());
        assertEquals("length", sugerir(Lenguaje.TYPESCRIPT, "a.b.", "len").get(0).insercion());
        assertEquals("append(${cursor})", sugerir(Lenguaje.PYTHON, "xs.", "app").get(0).insercion());
        assertEquals("stream()", sugerir(Lenguaje.JAVA, "items.", "str").get(0).insercion());
        assertTrue(titulos(sugerir(Lenguaje.JAVASCRIPT, "foo(x).", "th")).contains("then"));
    }

    @Test
    void sinPuntoONumeroNoHayContexto() {
        assertNull(sugerir(Lenguaje.JAVASCRIPT, "const x = ", "ma"));
        assertNull(sugerir(Lenguaje.JAVASCRIPT, "const x = 3.", "ma"));
        assertNull(sugerir(Lenguaje.JAVASCRIPT, "lista.", "zzz"));
        assertNull(sugerir(Lenguaje.JAVA, "x", "y"));
        assertNull(sugerir(Lenguaje.TEXTO, "<a ", "hr"));
        assertNull(Contextual.sugerir(null, "a", "a"));
        assertNull(Contextual.sugerir(Lenguaje.HTML, "ab", "otra"));
    }

    @Test
    void vocabularioUsaElContextoYSinContextoLasPalabrasDeSiempre() {
        List<Opcion> css = Vocabulario.buscar(Lenguaje.CSS, null, "dis", ".a {\n  dis");
        assertEquals("display", css.get(0).titulo());
        assertEquals("function", Vocabulario.buscar(Lenguaje.JAVASCRIPT, null, "fun", "const a = fun").get(0).titulo());
        assertEquals(List.of(), Vocabulario.buscar(Lenguaje.HTML, null, "hr", "<a href=\"un valor hr"));
    }
}
