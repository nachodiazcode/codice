package codice.guias;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuiasTest {
    @Test
    void lasGuiasIncluidasSeLeenCompletas() {
        List<Guia> guias = Biblioteca.incluidas();
        assertEquals(List.of("docker", "aws-s3", "jira-autonomia"), guias.stream().map(Guia::id).toList());
        for (Guia g : guias) {
            assertTrue(g.pasos().size() >= 10, g.id() + " tiene " + g.pasos().size() + " pasos");
            assertFalse(g.resumen().isBlank());
            for (Guia.Paso p : g.pasos()) {
                assertFalse(p.titulo().isBlank());
                assertFalse(p.bloques().isEmpty(), g.id() + ": «" + p.titulo() + "» está vacío");
                // Toda marca {{dato}} usada tiene que estar declarada en la guía.
                for (Guia.Bloque b : p.bloques()) {
                    String completo = g.completar(b.contenido() + p.verificar(), Map.of());
                    assertFalse(completo.contains("{{"), g.id() + ": dato sin declarar en «" + p.titulo() + "»");
                }
            }
        }
        Guia docker = guias.get(0);
        Guia.Paso dockerfile = docker.pasos().stream().filter(p -> p.titulo().contains("Dockerfile")).findFirst()
                .orElseThrow();
        Guia.Bloque archivo = dockerfile.bloques().stream().filter(b -> b.tipo() == Guia.Bloque.Tipo.ARCHIVO)
                .findFirst().orElseThrow();
        assertEquals("Dockerfile", archivo.nombre());
        assertTrue(archivo.contenido().startsWith("# Etapa 1"));
        assertEquals("test -f Dockerfile", dockerfile.verificar());
    }

    @Test
    void laGuiaDeJiraTraePlantillasYConsultas() {
        Guia jira = Biblioteca.incluidas().get(2);
        List<Guia.Bloque> bloques = jira.pasos().stream().flatMap(p -> p.bloques().stream()).toList();
        assertTrue(bloques.stream().filter(b -> b.nombre().equals("jql")).count() >= 6);
        assertTrue(bloques.stream().filter(b -> b.nombre().equals("plantilla")).count() >= 4);
        // La plantilla del PR trae «## Qué cambia» y no debe partirse en pasos nuevos.
        assertTrue(jira.pasos().stream().noneMatch(p -> p.titulo().equals("Qué cambia")));
        assertEquals("project = WEB AND sprint in openSprints() AND assignee = currentUser()",
                jira.completar("project = {{proyecto}} AND sprint in openSprints() AND assignee = currentUser()",
                        Map.of()));
    }

    @Test
    void completaDatosYRechazaLosPeligrosos() {
        Guia aws = Biblioteca.incluidas().get(1);
        assertEquals("aws s3 mb s3://mi-sitio-2026 --region us-east-1",
                aws.completar("aws s3 mb s3://{{bucket}} --region {{region}}", Map.of()));
        assertEquals("aws s3 mb s3://portafolio-ana --region sa-east-1",
                aws.completar("aws s3 mb s3://{{bucket}} --region {{region}}",
                        Map.of("bucket", " portafolio-ana ", "region", "sa-east-1")));
        assertTrue(Guia.valorSeguro("d1234abcd.cloudfront.net"));
        assertTrue(Guia.valorSeguro(""));
        assertFalse(Guia.valorSeguro("x; rm -rf ~"));
        assertFalse(Guia.valorSeguro("$(whoami)"));
        assertFalse(Guia.valorSeguro("con espacio"));
    }

    @Test
    void leeElFormatoMarkdown() {
        Guia g = LectorGuia.leer("""
                ---
                id: Mi Guía
                titulo: Prueba
                minutos: 15 min
                variable: nombre = ana | Tu nombre
                ---
                ## Uno
                Hola **{{nombre}}**.

                ```comando
                echo {{nombre}}
                ```

                ```verificar
                true
                ```
                ## Dos
                ```archivo notas/a.txt
                ## esto no es un paso nuevo
                ```
                """);
        assertEquals("mi-gu-a", g.id());
        assertEquals(15, g.minutos());
        assertEquals(2, g.pasos().size());
        assertEquals("Tu nombre", g.variables().get(0).ayuda());
        assertEquals(List.of(Guia.Bloque.Tipo.TEXTO, Guia.Bloque.Tipo.COMANDO),
                g.pasos().get(0).bloques().stream().map(Guia.Bloque::tipo).toList());
        assertEquals("true", g.pasos().get(0).verificar());
        assertEquals("## esto no es un paso nuevo", g.pasos().get(1).bloques().get(0).contenido());
        assertEquals("notas/a.txt", g.pasos().get(1).bloques().get(0).nombre());
    }

    @Test
    void markdownAHtmlSeguro() {
        String html = LectorGuia.html("""
                Texto con **negrita**, `docker <ps>` y [docs](https://docs.docker.com) y [malo](javascript:alert(1)).

                - uno
                - dos

                > Consejo
                > ⚠ Cuidado
                <script>alert(1)</script>
                """, "aaaaaa", "bbbbbb", "cccccc");
        assertTrue(html.contains("<b>negrita</b>"), html);
        assertTrue(html.contains("docker &lt;ps&gt;"), html);
        assertTrue(html.contains("<a href='https://docs.docker.com'>docs</a>"), html);
        assertFalse(html.contains("href='javascript"), html);
        assertTrue(html.contains("<ul><li>uno</li><li>dos</li></ul>"), html);
        assertTrue(html.contains("bgcolor='#bbbbbb'"), html);
        assertTrue(html.contains("bgcolor='#cccccc'"), html);
        assertFalse(html.contains("<script>"), html);
    }

    @Test
    void elAvanceSeGuardaYVuelve(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("guias.json");
        Avance a = Avance.cargar(archivo);
        a.marcar("docker", 0, true);
        a.marcar("docker", 3, true);
        a.marcar("docker", 3, false);
        a.ultimo("docker", 4);
        a.datos("docker").put("app", "portafolio");
        a.guardar();

        Avance b = Avance.cargar(archivo);
        assertTrue(b.hecho("docker", 0));
        assertFalse(b.hecho("docker", 3));
        assertEquals(1, b.cuantos("docker"));
        assertEquals(4, b.ultimo("docker"));
        assertEquals("portafolio", b.datos("docker").get("app"));

        Files.writeString(archivo, "{ esto no es json");
        assertEquals(0, Avance.cargar(archivo).cuantos("docker"));
    }

    @Test
    void lasGuiasPropiasSeSumanYPuedenReemplazar(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("figma.md"), "---\nid: figma\ntitulo: De Figma a código\n---\n## Paso\nHola\n");
        Files.writeString(dir.resolve("docker.md"), "---\nid: docker\ntitulo: Mi Docker\n---\n## Paso\nHola\n");
        Files.writeString(dir.resolve("rota.md"), "sin pasos");
        List<Guia> todas = Biblioteca.cargar(dir);
        assertEquals(List.of("docker", "aws-s3", "jira-autonomia", "figma"), todas.stream().map(Guia::id).toList());
        assertEquals("Mi Docker", todas.get(0).titulo());
    }

    @Test
    void comprobarCorreComandosEnLaCarpeta(@TempDir Path dir) throws Exception {
        assumeTrue(!System.getProperty("os.name").toLowerCase().contains("win"));
        Files.writeString(dir.resolve("Dockerfile"), "FROM nginx\n");
        assertTrue(Comprobador.comprobar("test -f Dockerfile", dir).ok());
        assertFalse(Comprobador.comprobar("test -f nginx.conf", dir).ok());
        Comprobador.Resultado eco = Comprobador.comprobar("echo hola; exit 3", dir);
        assertFalse(eco.ok());
        assertEquals("hola", eco.salida());
        assertTrue(Comprobador.comprobar("", dir).ok());
    }
}
