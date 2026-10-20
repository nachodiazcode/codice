package codice.profe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Lenguaje;
import codice.ia.Completar;
import org.junit.jupiter.api.Test;

class ProfeTest {
    @Test
    void unArchivoVacioSaludaYUnoConCodigoSigue() {
        assertEquals("bienvenida", Profe.mirar(Lenguaje.JAVASCRIPT, "").id());
        assertEquals("seguimiento", Profe.mirar(Lenguaje.JAVASCRIPT, "const n = 1;\n").id());
    }

    @Test
    void fetchSinDireccionEmpiezaPorLaUrl() {
        Profe.Clase clase = Profe.mirar(Lenguaje.JAVASCRIPT, "fetch(\n");
        assertEquals("api-js", clase.id());
        assertEquals(0, clase.indice());
        assertEquals(6, clase.total());
        assertFalse(clase.lista());
    }

    @Test
    void conDireccionYAwaitFaltaRevisarElEstado() {
        String codigo = """
                const direccion = "https://api.ejemplo.com/libros";
                const respuesta = await fetch(direccion);
                """;
        Profe.Clase clase = Profe.mirar(Lenguaje.JSX, codigo);
        assertEquals("api-js", clase.id());
        assertEquals(2, clase.indice());
        assertTrue(clase.voz().contains("respuesta.ok"));
    }

    @Test
    void laClaseDeJsTerminaCuandoEstanTodosLosPasos() {
        String codigo = """
                const direccion = "https://api.ejemplo.com/libros";
                try {
                  const respuesta = await fetch(direccion);
                  if (!respuesta.ok) {
                    throw new Error("La API respondió " + respuesta.status);
                  }
                  const datos = await respuesta.json();
                  console.log(datos);
                } catch (error) {
                  console.error("No pude conectar.", error);
                }
                """;
        Profe.Clase clase = Profe.mirar(Lenguaje.TYPESCRIPT, codigo);
        assertTrue(clase.lista());
        assertEquals("api-js", clase.id());
    }

    @Test
    void httpClientAbreLaClaseDeJavaEnElPedido() {
        Profe.Clase clase = Profe.mirar(Lenguaje.JAVA, "HttpClient cliente = HttpClient.newHttpClient();\n");
        assertEquals("api-java", clase.id());
        assertEquals(1, clase.indice());
    }

    @Test
    void wordpressAvanzaDespuesDeLaLlamada() {
        Profe.Clase clase = Profe.mirar(Lenguaje.PHP, "$respuesta = wp_remote_get($url);\n");
        assertEquals("api-php", clase.id());
        assertEquals(1, clase.indice());
    }

    @Test
    void pythonPideElEstadoDespuesDelGet() {
        Profe.Clase clase = Profe.mirar(Lenguaje.PYTHON,
                "respuesta = requests.get(\"https://api.ejemplo.com/libros\", timeout=10)\n");
        assertEquals("api-python", clase.id());
        assertEquals(1, clase.indice());
    }

    @Test
    void laPreguntaDeConectarAbreElPrimerPaso() {
        Profe.Clase clase = Profe.responder("estoy conectandome a una api", Lenguaje.JAVASCRIPT);
        assertEquals("api-js", clase.id());
        assertEquals(0, clase.indice());
        assertEquals("api-php", Profe.responder("cómo me conecto a una API", Lenguaje.PHP).id());
        assertEquals("api-java", Profe.responder("cómo uso HttpClient", Lenguaje.TEXTO).id());
        assertNull(Profe.responder("qué es un quark", Lenguaje.JAVASCRIPT));
    }

    @Test
    void unCatchVacioYUnaClaveGananALaClase() {
        assertEquals("consejo-catch", Profe.mirar(Lenguaje.JAVASCRIPT,
                "try { fetch(\"https://api.ejemplo.com\"); } catch (e) { }\n").id());
        assertEquals("consejo-secreto", Profe.mirar(Lenguaje.JAVASCRIPT,
                "const api_key = \"supersecreto\";\nfetch(\"https://api.ejemplo.com\");\n").id());
    }

    @Test
    void innerHtmlEsperaAQueLaClaseDeLaApiTermine() {
        String codigo = """
                const direccion = "https://api.ejemplo.com/libros";
                try {
                  const respuesta = await fetch(direccion);
                  if (!respuesta.ok) throw new Error("mal");
                  const datos = await respuesta.json();
                  elemento.innerHTML = datos.titulo;
                } catch (error) {
                  console.error(error);
                }
                """;
        assertEquals("consejo-html", Profe.mirar(Lenguaje.JAVASCRIPT, codigo).id());
    }

    @Test
    void unaFuncionLargaSeParte() {
        StringBuilder codigo = new StringBuilder("function cargar() {\n");
        for (int i = 0; i < 45; i++) {
            codigo.append("  const x").append(i).append(" = ").append(i).append(";\n");
        }
        codigo.append("}\n");
        assertEquals("consejo-larga", Profe.mirar(Lenguaje.JAVASCRIPT, codigo.toString()).id());
    }

    @Test
    void laProsaDeLaIaConservaLosParrafos() {
        String texto = Completar.prosa("""
                ```markdown
                Primero decides la dirección.

                Después esperas la respuesta con await.
                ```
                """);
        assertTrue(texto.contains("\n\n"));
        assertTrue(texto.contains("await"));
        assertFalse(texto.contains("```"));
    }
}
