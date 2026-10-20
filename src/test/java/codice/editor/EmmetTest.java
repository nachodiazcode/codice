package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Emmet.Contexto;
import codice.editor.Emmet.Expansion;
import codice.editor.Emmet.Hallazgo;
import org.junit.jupiter.api.Test;

class EmmetTest {
    private static String html(String abreviatura) {
        Expansion e = Emmet.expandir(abreviatura, Contexto.HTML, "\t", "");
        return e == null ? null : e.texto();
    }

    private static String jsx(String abreviatura) {
        Expansion e = Emmet.expandir(abreviatura, Contexto.JSX, "\t", "");
        return e == null ? null : e.texto();
    }

    private static String css(String abreviatura) {
        Expansion e = Emmet.expandir(abreviatura, Contexto.CSS, "\t", "");
        return e == null ? null : e.texto();
    }

    @Test
    void etiquetasIdYClases() {
        assertEquals("<div></div>", html("div"));
        assertEquals("<div class=\"caja\"></div>", html(".caja"));
        assertEquals("<div id=\"app\"></div>", html("#app"));
        assertEquals("<section id=\"c\" class=\"a b\" title=\"x\"></section>", html("section.a.b#c[title=x]"));
        assertEquals("<p class=\"a b\"></p>", html("p.a[class=b]"));
    }

    @Test
    void hijosYHermanosEnBloque() {
        assertEquals("<ul>\n\t<li></li>\n\t<li></li>\n\t<li></li>\n</ul>", html("ul>li*3"));
        assertEquals("<div>\n\t<p></p>\n\t<p></p>\n</div>", html("div>p+p"));
        assertEquals("<div>\n\t<p><span></span></p>\n\t<p></p>\n</div>", html("div>p>span^p"));
        assertEquals("<header>\n\t<h1></h1>\n</header>\n<footer></footer>", html("(header>h1)+footer"));
    }

    @Test
    void loEnLineaSeQuedaEnLinea() {
        assertEquals("<p><a href=\"\"></a></p>", html("p>a"));
        assertEquals("<div><a href=\"\"></a><b></b></div>", html("div>a+b"));
        assertEquals("<a href=\"\"></a><b></b>", html("a+b"));
        assertEquals("<ul>\n\t<li><a href=\"\"></a></li>\n</ul>", html("ul>li>a"));
    }

    @Test
    void numeracion() {
        assertEquals("<ul>\n\t<li class=\"item1\"><a href=\"\">Enlace 1</a></li>\n"
                + "\t<li class=\"item2\"><a href=\"\">Enlace 2</a></li>\n</ul>", html("ul>li.item$*2>a{Enlace $}"));
        assertEquals("<li>01</li><li>02</li><li>03</li>".replace("</li><li>", "</li>\n<li>"), html("li{$$}*3"));
        assertEquals("<li class=\"n3\"></li>\n<li class=\"n2\"></li>\n<li class=\"n1\"></li>", html("li.n$@-*3"));
        assertEquals("<li class=\"n5\"></li>\n<li class=\"n6\"></li>", html("li.n$@5*2"));
        assertEquals("<h1></h1>\n<h2></h2>\n<h3></h3>", html("h$*3"));
    }

    @Test
    void etiquetasImplicitasSegunElPadre() {
        assertEquals("<ul>\n\t<li class=\"item\"></li>\n</ul>", html("ul>.item"));
        assertEquals("<table>\n\t<tr>\n\t\t<td class=\"x\"></td>\n\t</tr>\n</table>", html("table>tr>.x"));
        assertEquals("<p><span class=\"x\"></span></p>", html("p>.x"));
        assertEquals("<select name=\"\" id=\"\">\n\t<option class=\"o\"></option>\n</select>", html("select>.o"));
    }

    @Test
    void aliasYAtributos() {
        assertEquals("<a href=\"\"></a>", html("a"));
        assertEquals("<a href=\"http://\"></a>", html("a:link"));
        assertEquals("<img src=\"\" alt=\"\">", html("img"));
        assertEquals("<input type=\"checkbox\" name=\"\">", html("input:c"));
        assertEquals("<link rel=\"stylesheet\" href=\"style.css\">", html("link:css"));
        assertEquals("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">", html("meta:vp"));
        assertEquals("<input type=\"text\" disabled>", html("input[disabled]"));
        assertEquals("<a href=\"x\"></a>", html("a[href=x]"));
        assertEquals("<div data-id=\"7\" title=\"hola mundo\"></div>", html("div[data-id=7 title=\"hola mundo\"]"));
    }

    @Test
    void jsxUsaClassNameHtmlForYCierraLasVacias() {
        assertEquals("<div className=\"caja\"></div>", jsx(".caja"));
        assertEquals("<label htmlFor=\"a\"></label>", jsx("label[for=a]"));
        assertEquals("<input type=\"text\" disabled />", jsx("input[disabled]"));
        assertEquals("<img src=\"\" alt=\"\" />", jsx("img"));
        assertEquals("<button onClick={go}>Ir</button>", jsx("button[onClick={go}]{Ir}"));
        assertEquals("<Boton></Boton>", jsx("Boton"));
    }

    @Test
    void textoYRelleno() {
        assertEquals("Hola", html("{Hola}"));
        assertEquals("<p>Hola</p>", html("p{Hola}"));
        assertEquals("<p>Lorem ipsum dolor.</p>", html("p>lorem3"));
        assertTrue(html("lorem").split(" ").length == 30);
        assertTrue(html("texto5").startsWith("El equipo escribe"));
        assertEquals(2, html("p*2>lorem4").split("\n").length);
    }

    @Test
    void documentoYExpansionesFinales() {
        Expansion doc = Emmet.expandir("!", Contexto.HTML, "\t", "");
        assertTrue(doc.texto().startsWith("<!DOCTYPE html>\n<html lang=\"es\">"));
        assertTrue(doc.texto().contains("<title>Documento</title>"));
        assertEquals(2, doc.campos().size());
        assertEquals("Documento", doc.texto().substring(doc.campos().get(0).inicio(), doc.campos().get(0).fin()));
        assertEquals("<ul>\n\t<li></li>\n</ul>", html("ul+"));
        assertEquals("<table>\n\t<tr>\n\t\t<td></td>\n\t</tr>\n</table>", html("table+"));
    }

    @Test
    void camposDeTabulacion() {
        Expansion e = Emmet.expandir("ul>li*2>a", Contexto.HTML, "\t", "");
        // Cada enlace trae dos huecos: el href y el contenido.
        assertEquals(4, e.campos().size());
        for (Emmet.Campo c : e.campos()) {
            assertTrue(c.vacio());
        }
        assertEquals('"', e.texto().charAt(e.campos().get(0).inicio() - 1));
        assertEquals('>', e.texto().charAt(e.campos().get(1).inicio() - 1));
        Expansion enlace = Emmet.expandir("a:link", Contexto.HTML, "\t", "");
        assertEquals("http://", enlace.texto().substring(enlace.campos().get(0).inicio(), enlace.campos().get(0).fin()));
        Expansion div = Emmet.expandir("div", Contexto.HTML, "\t", "");
        assertEquals(5, div.campos().get(0).inicio());
        assertEquals(div.texto().length() - 6, div.campos().get(0).fin());
        assertEquals(div.texto().length(), div.fin());
    }

    @Test
    void laSangriaBaseSeAplicaACadaLinea() {
        Expansion e = Emmet.expandir("ul>li", Contexto.HTML, "  ", "    ");
        assertEquals("<ul>\n      <li></li>\n    </ul>", e.texto());
        assertEquals('>', e.texto().charAt(e.campos().get(0).inicio() - 1));
    }

    @Test
    void abreviaturasInvalidasDevuelvenNull() {
        for (String mala : new String[] {"ul>", "div>>p", "(div", "div)", "div*", "div[", ".", "#", "div*0",
                "div{", "a:", "+a", ">a", "div+", "div^", "(a)>b", "", " "}) {
            assertNull(Emmet.expandir(mala, Contexto.HTML, "\t", ""), mala);
        }
    }

    @Test
    void buscarLaAbreviaturaAntesDelCursor() {
        Hallazgo h = Emmet.buscar("  <p>ul>li*2", 12, Contexto.HTML, "\t", "  ");
        assertNotNull(h);
        assertEquals(5, h.inicio());
        assertEquals("ul>li*2", h.abreviatura());
        assertTrue(h.expansion().texto().startsWith("<ul>\n  \t<li></li>"));

        assertNull(Emmet.buscar("xul>li", 6, Contexto.HTML, "\t", ""));
        assertEquals("div.caja", Emmet.buscar("    div.caja", 12, Contexto.HTML, "\t", "    ").abreviatura());
        assertEquals("ul>li", Emmet.buscar("</p>ul>li", 9, Contexto.HTML, "\t", "").abreviatura());
        assertEquals("a{hola mundo}", Emmet.buscar("a{hola mundo}", 13, Contexto.HTML, "\t", "").abreviatura());
    }

    @Test
    void noConfundeProsaNiEtiquetasAbiertas() {
        assertNull(Emmet.buscar("hola mundo", 10, Contexto.HTML, "\t", ""));
        assertNull(Emmet.buscar("texto.otro", 10, Contexto.HTML, "\t", ""));
        assertNull(Emmet.buscar("<div cl", 7, Contexto.HTML, "\t", ""));
        assertNull(Emmet.buscar("<a href=\"ul>li", 14, Contexto.HTML, "\t", ""));
        assertNull(Emmet.buscar("", 0, Contexto.HTML, "\t", ""));
        assertNotNull(Emmet.buscar("<div>p", 6, Contexto.HTML, "\t", ""));
    }

    @Test
    void reconocidaYOperadores() {
        assertTrue(Emmet.reconocida("ul>li*3", Contexto.HTML));
        assertTrue(Emmet.reconocida("my-element", Contexto.HTML));
        assertFalse(Emmet.reconocida("foo", Contexto.HTML));
        assertTrue(Emmet.reconocida("Boton", Contexto.JSX));
        assertFalse(Emmet.reconocida("Boton", Contexto.HTML));
        assertTrue(Emmet.conOperadores("ul>li", Contexto.HTML));
        assertFalse(Emmet.conOperadores("section", Contexto.HTML));
        assertTrue(Emmet.conOperadores("!", Contexto.HTML));
    }

    @Test
    void envolver() {
        assertEquals("<div>hola</div>", Emmet.envolver("div", "hola", Contexto.HTML, "\t", "").texto());
        assertEquals("<div class=\"caja\">\n\ta\n\t\tb\n</div>",
                Emmet.envolver("div.caja", "a\n\tb", Contexto.HTML, "\t", "").texto());
        assertEquals("<ul>\n\t<li>uno</li>\n\t<li>dos</li>\n\t<li>tres</li>\n</ul>",
                Emmet.envolver("ul>li*", "uno\ndos\n\ntres", Contexto.HTML, "\t", "").texto());
        assertEquals("<nav>\n\t<ul>\n\t\ta\n\t\tb\n\t</ul>\n</nav>",
                Emmet.envolver("nav>ul", "a\nb", Contexto.HTML, "\t", "").texto());
        assertNull(Emmet.envolver("div", "x", Contexto.CSS, "\t", ""));
        assertNull(Emmet.envolver("div>", "x", Contexto.HTML, "\t", ""));
        assertEquals("<a href=\"\">Texto</a>", Emmet.envolver("a", "Texto", Contexto.HTML, "\t", "").texto());
    }

    @Test
    void cssNumerosUnidadesYColores() {
        assertEquals("margin: 10px;", css("m10"));
        assertEquals("margin: 10px 20px;", css("m10-20"));
        assertEquals("margin: 0 auto;", css("m0-auto"));
        assertEquals("margin: -10px;", css("m-10"));
        assertEquals("margin: 10px -5px;", css("m10--5"));
        assertEquals("width: 100%;", css("w100p"));
        assertEquals("height: 100vh;", css("h100vh"));
        assertEquals("font-size: 1.5em;", css("fz1.5e"));
        assertEquals("padding: 1rem 2rem;", css("p1r-2r"));
        assertEquals("line-height: 1.5;", css("lh1.5"));
        assertEquals("z-index: 10;", css("z10"));
        assertEquals("opacity: .5;", css("op.5"));
        assertEquals("color: #f00;", css("c#f00"));
        assertEquals("background-color: #111111;", css("bgc#1"));
        assertEquals("background-color: #e0e0e0;", css("bgc#e0"));
        assertEquals("border-radius: 50%;", css("bdrs50p"));
        assertEquals("margin-top: -5px;", css("mt-5"));
        assertEquals("padding: 10px !important;", css("p10!"));
        assertEquals("border: 1px solid #000;", css("bd1-s-#000"));
        assertEquals("box-shadow: 0 0 5px #000;", css("bxsh0-0-5-#000"));
        assertEquals("background-color: rgba(0,0,0,.5);", css("bgc:rgba(0,0,0,.5)"));
    }

    @Test
    void cssPalabrasYAtajosDeDeclaracion() {
        assertEquals("display: flex;", css("df"));
        assertEquals("display: flex;\nalign-items: center;\njustify-content: center;", css("df+aic+jcc"));
        assertEquals("justify-content: space-between;", css("jc:sb"));
        assertEquals("display: none;", css("d:n"));
        assertEquals("font-weight: bold;", css("fw:b"));
        assertEquals("font-family: arial,sans-serif;", css("ff:arial,sans-serif"));
        assertEquals("margin: auto;", css("m:auto"));
        assertEquals("margin: auto;", css("m:a"));
        assertEquals("position: absolute;", css("posa"));
        assertEquals("flex-direction: column;", css("fdc"));
        assertEquals("overflow: hidden;", css("ov:h"));
        assertEquals("color: red;", css("color:red"));
        assertEquals("background: none;", css("background:none"));
        assertEquals("max-width: 100%;", css("maxw100p"));
    }

    @Test
    void cssSinValorDejaUnCampo() {
        Expansion e = Emmet.expandir("m", Contexto.CSS, "\t", "");
        assertEquals("margin: ;", e.texto());
        assertEquals(1, e.campos().size());
        assertEquals(8, e.campos().get(0).inicio());
        Expansion varias = Emmet.expandir("m+p10", Contexto.CSS, "\t", "  ");
        assertEquals("margin: ;\n  padding: 10px;", varias.texto());
    }

    @Test
    void cssInvalido() {
        assertNull(css("foo"));
        assertNull(css("zzz10"));
        assertNull(css("m10-"));
        assertNull(css("+"));
        assertNull(css(""));
    }

    @Test
    void cssSoloAlInicioDeUnaDeclaracion() {
        assertEquals("m10-20", Emmet.buscar("  m10-20", 8, Contexto.CSS, "\t", "  ").abreviatura());
        assertEquals("df", Emmet.buscar(".a { df", 7, Contexto.CSS, "\t", "").abreviatura());
        assertEquals("p10", Emmet.buscar("color: red; p10", 15, Contexto.CSS, "\t", "").abreviatura());
        assertNull(Emmet.buscar("display: fl", 11, Contexto.CSS, "\t", ""));
        assertNull(Emmet.buscar("  .caja", 7, Contexto.CSS, "\t", ""));
        assertTrue(Emmet.conOperadores("df", Contexto.CSS));
        assertFalse(Emmet.conOperadores("margin", Contexto.CSS));
    }

    @Test
    void contextoPorLenguaje() {
        assertEquals(Contexto.HTML, Emmet.contexto(Lenguaje.HTML));
        assertEquals(Contexto.HTML, Emmet.contexto(Lenguaje.VUE));
        assertEquals(Contexto.HTML, Emmet.contexto(Lenguaje.PHP));
        assertEquals(Contexto.JSX, Emmet.contexto(Lenguaje.TSX));
        assertEquals(Contexto.CSS, Emmet.contexto(Lenguaje.SASS));
        assertNull(Emmet.contexto(Lenguaje.JAVA));
        assertNull(Emmet.contexto(null));
    }
}
