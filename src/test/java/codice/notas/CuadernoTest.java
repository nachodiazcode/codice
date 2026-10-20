package codice.notas;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CuadernoTest {
    private static final LocalDateTime T = LocalDateTime.of(2026, 10, 19, 9, 0);

    private static Apunte nota(Cuaderno c, String titulo, String texto, String etiquetas, boolean fijado, int minutos) {
        Apunte a = c.crear(T).con(titulo, texto, Cuaderno.parsearEtiquetas(etiquetas), fijado, T.plusMinutes(minutos));
        c.guardar(a);
        return a;
    }

    @Test
    void buscaSinImportarTildesNiMayusculasYConVariasPalabras() {
        Cuaderno c = Cuaderno.enMemoria();
        nota(c, "Reunión de planificación", "Hablar del presupuesto y los plazos", "trabajo", false, 1);
        nota(c, "Receta", "Tortilla de papas con cebolla", "cocina", false, 2);
        assertEquals(1, c.consultar("REUNION", null).size());
        assertEquals("Reunión de planificación", c.consultar("reunion plazos", null).get(0).titulo());
        assertEquals(0, c.consultar("reunion tortilla", null).size(), "todas las palabras deben estar");
        assertEquals(2, c.consultar("", null).size());
        assertEquals(1, c.consultar("papas", "cocina").size());
        assertEquals(0, c.consultar("papas", "trabajo").size());
        assertEquals(1, c.consultar("cocina", null).size(), "también busca en las etiquetas");
    }

    @Test
    void lasFijadasVanPrimeroYLuegoLasMasRecientes() {
        Cuaderno c = Cuaderno.enMemoria();
        nota(c, "Vieja", "", "", false, 1);
        nota(c, "Nueva", "", "", false, 30);
        nota(c, "Fijada antigua", "", "", true, 0);
        assertEquals(List.of("Fijada antigua", "Nueva", "Vieja"),
                c.consultar("", null).stream().map(Apunte::titulo).toList());
    }

    @Test
    void etiquetasSeLimpianYSeCuentan() {
        assertEquals(List.of("trabajo", "urgente", "ideas"), Cuaderno.parsearEtiquetas("#Trabajo, urgente  ideas ; #IDEAS"));
        assertTrue(Cuaderno.parsearEtiquetas(null).isEmpty());
        assertEquals(Cuaderno.MAXIMO_ETIQUETAS, Cuaderno.parsearEtiquetas("a b c d e f g h i j k l m n o").size());
        Cuaderno c = Cuaderno.enMemoria();
        nota(c, "1", "", "x y", false, 0);
        nota(c, "2", "", "x", false, 0);
        nota(c, "3", "", "z", false, 0);
        assertEquals(List.of("x", "y", "z"), List.copyOf(c.etiquetas().keySet()));
        assertEquals(2, c.etiquetas().get("x"));
    }

    @Test
    void elNombreSaleDelTituloODelTexto() {
        Cuaderno c = Cuaderno.enMemoria();
        assertEquals("Sin título", c.crear(T).nombre());
        assertEquals("Comprar pan", c.crear(T).con("", "\n- [ ] Comprar pan\nleche", List.of(), false, T).nombre());
        assertEquals("Idea", c.crear(T).con("  Idea ", "texto", List.of(), false, T).nombre());
        Apunte a = c.crear(T).con("Idea", "Idea\nsegunda línea", List.of(), false, T);
        assertEquals("segunda línea", a.vistaPrevia());
        assertEquals(3, a.palabras());
    }

    @Test
    void sobreviveAGuardarYCargar(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("x/cuaderno.json");
        Cuaderno c = new Cuaderno(archivo);
        Apunte a = nota(c, "Con \"comillas\"", "línea 1\nlínea 2\ttab", "uno dos", true, 5);
        c.guardarEnDisco();
        Cuaderno d = Cuaderno.cargar(archivo);
        assertEquals(1, d.todos().size());
        assertEquals(a, d.buscar(a.id()));
        d.borrar(a.id());
        assertNull(d.buscar(a.id()));
        assertDoesNotThrow(Cuaderno.enMemoria()::guardarEnDisco);
    }

    @Test
    void archivoDanadoNoTumbaNada(@TempDir Path carpeta) throws Exception {
        Path archivo = carpeta.resolve("c.json");
        Files.writeString(archivo, "{ no es json");
        assertTrue(Cuaderno.cargar(archivo).todos().isEmpty());
        Files.writeString(archivo, "{\"notas\":[{\"id\":\"a\",\"titulo\":\"Buena\",\"creado\":\"2026-10-19T09:00\"},{\"titulo\":\"sin fecha\"},3]}");
        assertEquals(1, Cuaderno.cargar(archivo).todos().size());
    }

    @Test
    void exportaAMarkdownConNombreSeguro() {
        Apunte a = Cuaderno.enMemoria().crear(T).con("Ñandú: ¿ideas/2026?", "Contenido", List.of("zoo", "ideas"), false, T);
        String md = Cuaderno.aMarkdown(a);
        assertTrue(md.startsWith("# Ñandú: ¿ideas/2026?\n\nContenido"));
        assertTrue(md.contains("#zoo #ideas"));
        assertEquals("nandu-ideas-2026.md", Cuaderno.nombreDeArchivo(a));
        assertEquals("sin-titulo.md", Cuaderno.nombreDeArchivo(Cuaderno.enMemoria().crear(T)));
    }
}
