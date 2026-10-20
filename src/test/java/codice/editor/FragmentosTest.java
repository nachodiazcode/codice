package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import javax.swing.JTextArea;
import org.fife.ui.autocomplete.DefaultCompletionProvider;
import org.fife.ui.autocomplete.TemplateCompletion;
import org.junit.jupiter.api.Test;

class FragmentosTest {
    @Test
    void buscaSinDistinguirMayusculasEIncluyeElDisparadorCompleto() {
        assertEquals("html5", Fragmentos.buscar(Lenguaje.HTML, "HT").get(0).disparador());
        assertEquals("html5", Fragmentos.buscar(Lenguaje.HTML, "HTML5").get(0).disparador());
        assertEquals("useState", Fragmentos.buscar(Lenguaje.TSX, "usesta").get(0).disparador());
        assertTrue(Fragmentos.buscar(Lenguaje.HTML, "desconocido").isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.HTML, "").isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.HTML, null).isEmpty());
        assertTrue(Fragmentos.buscar(null, "fn").isEmpty());
    }

    @Test
    void cadaDocumentoRecibeLosFragmentosDeSuLenguaje() {
        assertTrue(Fragmentos.buscar(Lenguaje.PYTHON, "def").get(0).plantilla().startsWith("def "));
        assertTrue(Fragmentos.buscar(Lenguaje.JAVASCRIPT, "def").isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.JAVASCRIPT, "useState").isEmpty());
        assertFalse(Fragmentos.buscar(Lenguaje.JSX, "useState").isEmpty());
        assertFalse(Fragmentos.buscar(Lenguaje.TSX, "useState").isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.VUE, "html5").isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.SVELTE, "html5").isEmpty());
        assertFalse(Fragmentos.buscar(Lenguaje.VUE, "form").isEmpty());
        assertEquals(Fragmentos.para(Lenguaje.CSS), Fragmentos.para(Lenguaje.SASS));
        assertEquals(Fragmentos.para(Lenguaje.CSS), Fragmentos.para(Lenguaje.LESS));
        assertTrue(Fragmentos.para(Lenguaje.TEXTO).isEmpty());
        assertTrue(Fragmentos.para(null).isEmpty());
        assertTrue(Fragmentos.buscar(Lenguaje.TYPESCRIPT, "fn").get(0).plantilla().contains(": ${tipo}"));
        assertFalse(Fragmentos.buscar(Lenguaje.JAVASCRIPT, "fn").get(0).plantilla().contains(": ${tipo}"));
    }

    @Test
    void elCatalogoEsInmutableYNoRepiteDisparadores() {
        assertThrows(UnsupportedOperationException.class, () -> Fragmentos.para(Lenguaje.HTML).clear());
        assertThrows(UnsupportedOperationException.class, () -> Fragmentos.buscar(Lenguaje.HTML, "h").clear());
        for (Lenguaje lenguaje : Lenguaje.values()) {
            List<Fragmentos.Fragmento> fragmentos = Fragmentos.para(lenguaje);
            assertEquals(fragmentos.size(), new HashSet<>(fragmentos.stream()
                    .map(Fragmentos.Fragmento::disparador).toList()).size(), lenguaje.nombre);
        }
    }

    @Test
    void todasLasPlantillasSeInsertanConLaSintaxisRealDelComplemento() {
        DefaultCompletionProvider proveedor = new DefaultCompletionProvider();
        for (Lenguaje lenguaje : Lenguaje.values()) {
            for (Fragmentos.Fragmento fragmento : Fragmentos.para(lenguaje)) {
                assertFalse(fragmento.descripcion().isBlank(), fragmento.disparador());
                assertEquals(1, fragmento.plantilla().split("\\$\\{cursor}", -1).length - 1,
                        fragmento.disparador());
                TemplateCompletion plantilla = new TemplateCompletion(proveedor, fragmento.disparador(),
                        fragmento.descripcion(), fragmento.plantilla());
                var insercion = plantilla.getInsertionInfo(editor(), true);
                assertFalse(insercion.getTextToInsert().contains("${"), fragmento.disparador());
                assertTrue(insercion.getDefaultEndOffs() >= 0, fragmento.disparador());
            }
        }
    }

    @Test
    void losCamposRepetidosSeReconocenComoUnaSolaVariableEditable() {
        Fragmentos.Fragmento bucle = Fragmentos.buscar(Lenguaje.JAVA, "fori").get(0);
        TemplateCompletion plantilla = completar(bucle);
        assertEquals(2, plantilla.getParamCount());
        assertEquals("i", plantilla.getParam(0).getName());
        assertEquals("limite", plantilla.getParam(1).getName());
        assertEquals("for (int i = 0; i < limite; i++) {\n    \n}",
                plantilla.getInsertionInfo(editor(), true).getTextToInsert());

        Fragmentos.Fragmento etiqueta = Fragmentos.buscar(Lenguaje.XML, "tag").get(0);
        assertEquals(1, completar(etiqueta).getParamCount());
        assertEquals("<elemento></elemento>",
                completar(etiqueta).getInsertionInfo(editor(), true).getTextToInsert());
    }

    @Test
    void phpConservaLosDolaresYPermiteEditarElNombreDeLaVariable() {
        Fragmentos.Fragmento funcion = Fragmentos.buscar(Lenguaje.PHP, "fn").get(0);
        TemplateCompletion plantilla = completar(funcion);
        assertEquals(2, plantilla.getParamCount());
        assertEquals("parametro", plantilla.getParam(1).getName());
        String insertado = plantilla.getInsertionInfo(editor(), true).getTextToInsert();
        assertTrue(insertado.startsWith("function nombre($parametro)"));
        assertFalse(insertado.contains("$$"));
    }

    private static TemplateCompletion completar(Fragmentos.Fragmento fragmento) {
        return new TemplateCompletion(new DefaultCompletionProvider(), fragmento.disparador(),
                fragmento.descripcion(), fragmento.plantilla());
    }

    private static JTextArea editor() {
        JTextArea area = new JTextArea();
        area.setTabSize(4);
        return area;
    }
}
