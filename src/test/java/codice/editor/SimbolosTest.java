package codice.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codice.editor.Simbolos.Simbolo;
import java.util.List;
import org.junit.jupiter.api.Test;

class SimbolosTest {
    private static List<String> nombres(String texto, Lenguaje lenguaje) {
        return Simbolos.extraer(texto, lenguaje).stream().map(s -> s.tipo() + ":" + s.nombre()).toList();
    }

    @Test
    void java() {
        String codigo = """
                package demo;

                public final class Ventana implements Runnable {
                    private int x = 3;

                    public Ventana(int x) {
                        this.x = x;
                    }

                    public static <T> List<T> listar(Map<String, T> mapa) throws IOException {
                        if (mapa.isEmpty()) {
                            return null;
                        }
                        return new ArrayList<>();
                    }

                    // void comentado() {
                    void correr() {
                        for (int i = 0; i < 3; i++) {
                        }
                    }

                    interface Oyente { }
                    enum Modo { A, B }
                    record Par(int a, int b) { }
                }
                """;
        assertEquals(List.of("clase:Ventana", "constructor:Ventana", "método:listar", "método:correr",
                "interfaz:Oyente", "enumeración:Modo", "registro:Par"), nombres(codigo, Lenguaje.JAVA));
        Simbolo clase = Simbolos.extraer(codigo, Lenguaje.JAVA).get(0);
        assertEquals(2, clase.linea());
        assertEquals(0, clase.nivel());
        assertEquals(1, Simbolos.extraer(codigo, Lenguaje.JAVA).get(1).nivel());
    }

    @Test
    void javascriptYTypescript() {
        String codigo = """
                import x from 'y';
                export default function iniciar() {}
                export async function cargar(url) {}
                const sumar = (a, b) => a + b;
                const doble = async x => x * 2;
                let viejo = function () {};
                const numero = 5;
                export class Servicio extends Base {
                  constructor() { super(); }
                  async pedir(id) {
                    if (id) {
                    }
                  }
                  static crear() {
                  }
                }
                export interface Usuario { id: number }
                type Id = string | number;
                """;
        assertEquals(List.of("función:iniciar", "función:cargar", "función:sumar", "función:doble", "función:viejo",
                "clase:Servicio", "método:constructor", "método:pedir", "método:crear", "interfaz:Usuario", "tipo:Id"),
                nombres(codigo, Lenguaje.TYPESCRIPT));
    }

    @Test
    void python() {
        String codigo = "import os\n\nclass A:\n    def uno(self):\n        pass\n\nasync def dos():\n    pass\n";
        List<Simbolo> s = Simbolos.extraer(codigo, Lenguaje.PYTHON);
        assertEquals(List.of("clase:A", "función:uno", "función:dos"),
                s.stream().map(x -> x.tipo() + ":" + x.nombre()).toList());
        assertEquals(1, s.get(1).nivel());
        assertEquals(0, s.get(2).nivel());
    }

    @Test
    void php() {
        String codigo = "<?php\nnamespace App;\nabstract class Repo {\n    public static function buscar($id) {}\n}\nfunction ayuda() {}\n";
        assertEquals(List.of("clase:Repo", "función:buscar", "función:ayuda"), nombres(codigo, Lenguaje.PHP));
    }

    @Test
    void cssSoloSelectoresDeNivelSuperior() {
        String codigo = ".caja {\n  color: red;\n}\n@media (max-width: 600px) {\n  .caja {\n  }\n}\nbody > p {\n}\n";
        assertEquals(List.of("selector:.caja", "selector:@media (max-width: 600px)", "selector:body > p"),
                nombres(codigo, Lenguaje.CSS));
    }

    @Test
    void markdownIgnoraBloquesDeCodigo() {
        String codigo = "# Título\n\ntexto\n\n```sh\n# comentario\n```\n\n## Sub\n";
        List<Simbolo> s = Simbolos.extraer(codigo, Lenguaje.MARKDOWN);
        assertEquals(List.of("Título", "Sub"), s.stream().map(Simbolo::nombre).toList());
        assertEquals(1, s.get(1).nivel());
    }

    @Test
    void sqlShellYamlHtml() {
        assertEquals(List.of("table:usuarios", "view:v_activos"),
                nombres("CREATE TABLE IF NOT EXISTS usuarios (id int);\ncreate or replace view v_activos as select 1;",
                        Lenguaje.SQL));
        assertEquals(List.of("función:desplegar", "función:limpiar"),
                nombres("desplegar() {\n  echo\n}\nfunction limpiar {\n}\nfunction limpiar() {\n}\n", Lenguaje.SHELL)
                        .subList(0, 2));
        assertEquals(List.of("clave:nombre", "clave:servicios"), nombres("nombre: x\nservicios:\n  web: 1\n", Lenguaje.YAML));
        assertEquals(List.of("sección:Hola", "div:#caja"),
                nombres("<h1>Hola</h1>\n<div id=\"caja\">\n</div>\n", Lenguaje.HTML));
    }

    @Test
    void buscarPorNombreExacto() {
        List<Simbolo> todos = Simbolos.extraer("class A {}\nclass B {}\nfunction A() {}", Lenguaje.JAVASCRIPT);
        assertEquals(2, Simbolos.buscar(todos, "A").size());
        assertTrue(Simbolos.buscar(todos, "Z").isEmpty());
    }

    @Test
    void textosEnormesOLenguajesSinSoporteNoSeAnalizan() {
        assertTrue(Simbolos.extraer("x".repeat(Simbolos.MAXIMO_CARACTERES + 1), Lenguaje.JAVA).isEmpty());
        assertTrue(Simbolos.extraer("class A {}", Lenguaje.TEXTO).isEmpty());
    }

    @Test
    void lineasGigantescasSeSaltan() {
        String minificado = "function a(){}" + "x".repeat(500) + "\nfunction b() {}";
        assertEquals(List.of("función:b"), nombres(minificado, Lenguaje.JAVASCRIPT));
    }
}
