package codice.editor;

import codice.editor.Fragmentos.Fragmento;
import java.util.List;

/** Más fragmentos por lenguaje; se suman a los de {@link Fragmentos} sin repetir disparadores. */
final class FragmentosExtra {
    private FragmentosExtra() {
    }

    private static Fragmento f(String disparador, String descripcion, String plantilla) {
        return new Fragmento(disparador, descripcion, plantilla);
    }

    static final List<Fragmento> JS = List.of(
            f("foreach", "Recorrer una colección con una función",
                    "${coleccion}.forEach((${elemento}) => {\n\t${cursor}\n});"),
            f("map", "Transformar cada elemento de una colección",
                    "const ${resultado} = ${coleccion}.map((${elemento}) => ${cursor});"),
            f("filter", "Quedarse con los elementos que cumplen una condición",
                    "const ${resultado} = ${coleccion}.filter((${elemento}) => ${cursor});"),
            f("reduce", "Resumir una colección en un solo valor",
                    "const ${resultado} = ${coleccion}.reduce((${acumulado}, ${elemento}) => ${cursor}, ${inicial});"),
            f("try", "Capturar un error",
                    "try {\n\t${cursor}\n} catch (${error}) {\n\tconsole.error(${error});\n}"),
            f("fetch", "Pedir datos JSON a una dirección",
                    "const ${respuesta} = await fetch(${url});\nif (!${respuesta}.ok) {\n\tthrow new Error('Error ' + ${respuesta}.status);\n}\nconst ${datos} = await ${respuesta}.json();${cursor}"),
            f("timeout", "Ejecutar algo pasado un tiempo",
                    "setTimeout(() => {\n\t${cursor}\n}, ${milisegundos});"),
            f("listener", "Reaccionar a un evento",
                    "${elemento}.addEventListener('${evento}', (${e}) => {\n\t${cursor}\n});"),
            f("qs", "Buscar un elemento del documento",
                    "const ${elemento} = document.querySelector('${selector}');${cursor}"),
            f("promise", "Crear una promesa",
                    "new Promise((resolve, reject) => {\n\t${cursor}\n});"),
            f("import", "Importar de un módulo", "import ${nombre} from '${modulo}';${cursor}"),
            f("class", "Clase con constructor",
                    "class ${Nombre} {\n\tconstructor(${parametros}) {\n\t\t${cursor}\n\t}\n}"),
            f("switch", "Elegir según un valor",
                    "switch (${valor}) {\n\tcase ${caso}:\n\t\t${cursor}\n\t\tbreak;\n\tdefault:\n\t\tbreak;\n}"));

    static final List<Fragmento> TS = List.of(
            f("interface", "Interfaz con campos", "interface ${Nombre} {\n\t${campo}: ${tipo};\n\t${cursor}\n}"),
            f("type", "Alias de tipo", "type ${Nombre} = ${tipo};${cursor}"),
            f("enum", "Enumeración", "enum ${Nombre} {\n\t${Valor} = '${valor}',\n\t${cursor}\n}"));

    static final List<Fragmento> REACT = List.of(
            f("useRef", "Referencia mutable o a un elemento; requiere importar useRef de React",
                    "const ${referencia} = useRef(${valorInicial});${cursor}"),
            f("useMemo", "Valor calculado que se recuerda; requiere importar useMemo de React",
                    "const ${valor} = useMemo(() => {\n\treturn ${cursor};\n}, [${dependencias}]);"),
            f("useCallback", "Función estable entre renders; requiere importar useCallback de React",
                    "const ${funcion} = useCallback((${parametros}) => {\n\t${cursor}\n}, [${dependencias}]);"),
            f("rfcp", "Componente con propiedades",
                    "export default function ${Componente}({ ${propiedades} }) {\n\treturn (\n\t\t<div>${cursor}</div>\n\t);\n}"));

    static final List<Fragmento> PYTHON = List.of(
            f("class", "Clase con constructor", "class ${Nombre}:\n\tdef __init__(self, ${parametros}):\n\t\t${cursor}"),
            f("main", "Punto de entrada del script", "if __name__ == \"__main__\":\n\t${cursor}"),
            f("try", "Capturar un error", "try:\n\t${cursor}\nexcept ${Error} as ${e}:\n\tprint(${e})"),
            f("with", "Abrir un archivo y cerrarlo solo",
                    "with open(${ruta}, encoding=\"utf-8\") as ${archivo}:\n\t${cursor}"),
            f("comp", "Lista construida a partir de otra",
                    "[${expresion} for ${elemento} in ${elementos}${cursor}]"),
            f("async", "Función asíncrona", "async def ${nombre}(${parametros}):\n\t${cursor}"),
            f("dataclass", "Datos con campos tipados", "@dataclass\nclass ${Nombre}:\n\t${campo}: ${tipo}\n\t${cursor}"));

    static final List<Fragmento> JAVA = List.of(
            f("class", "Clase con constructor",
                    "public class ${Nombre} {\n\tpublic ${Nombre}(${parametros}) {\n\t\t${cursor}\n\t}\n}"),
            f("foreach", "Recorrer una colección", "for (${Tipo} ${elemento} : ${elementos}) {\n\t${cursor}\n}"),
            f("trycatch", "Capturar una excepción",
                    "try {\n\t${cursor}\n} catch (${Excepcion} ${e}) {\n\t${e}.printStackTrace();\n}"),
            f("stream", "Filtrar y transformar con streams",
                    "${coleccion}.stream()\n\t.filter(${elemento} -> ${condicion})\n\t.map(${elemento} -> ${transformacion})\n\t.toList();${cursor}"),
            f("record", "Registro inmutable", "public record ${Nombre}(${campos}) {\n\t${cursor}\n}"),
            f("junit", "Prueba con JUnit 5", "@Test\nvoid ${nombre}() {\n\t${cursor}\n}"));

    static final List<Fragmento> CSS = List.of(
            f("center", "Centrar con cuadrícula", "display: grid;\nplace-items: center;\n${cursor}"),
            f("mq", "Regla para pantallas anchas o estrechas", "@media (min-width: ${ancho}) {\n\t${cursor}\n}"),
            f("keyframes", "Animación por pasos",
                    "@keyframes ${nombre} {\n\tfrom {\n\t\t${inicio}\n\t}\n\tto {\n\t\t${cursor}\n\t}\n}"),
            f("transition", "Transición suave", "transition: ${propiedad} ${duracion} ease;${cursor}"),
            f("truncate", "Cortar el texto con puntos suspensivos",
                    "overflow: hidden;\ntext-overflow: ellipsis;\nwhite-space: nowrap;\n${cursor}"),
            f("absolute", "Colocar un elemento sobre su contenedor",
                    "position: absolute;\ninset: ${margen};\n${cursor}"),
            f("autofit", "Cuadrícula que se adapta al ancho",
                    "display: grid;\ngrid-template-columns: repeat(auto-fit, minmax(${minimo}, 1fr));\ngap: ${espacio};\n${cursor}"),
            f("reset", "Reinicio básico de márgenes",
                    "*,\n*::before,\n*::after {\n\tbox-sizing: border-box;\n\tmargin: 0;\n}\n${cursor}"),
            f("shadow", "Sombra suave",
                    "box-shadow: 0 ${desplazamiento} ${difuminado} rgba(0, 0, 0, 0.15);${cursor}"));

    static final List<Fragmento> MARKDOWN = List.of(
            f("code", "Bloque de código con lenguaje", "```${lenguaje}\n${cursor}\n```"),
            f("details", "Texto que se despliega",
                    "<details>\n<summary>${resumen}</summary>\n\n${cursor}\n\n</details>"),
            f("front", "Datos iniciales del documento", "---\ntitle: ${titulo}\ndate: ${fecha}\n---\n\n${cursor}"));

    // TemplateCompletion interpreta $$ como un dólar literal, también ante un campo.
    static final List<Fragmento> PHP = List.of(
            f("class", "Clase con constructor",
                    "class ${Nombre} {\n\tpublic function __construct(private $$${dependencia}) {\n\t}\n\n\t${cursor}\n}"),
            f("pdo", "Consulta preparada con PDO",
                    "$$${consulta} = $$${conexion}->prepare('${sentencia}');\n$$${consulta}->execute([${parametros}]);\n$$${filas} = $$${consulta}->fetchAll(PDO::FETCH_ASSOC);${cursor}"),
            f("input", "Leer un dato del formulario sin avisos", "$$${dato} = $$_POST['${campo}'] ?? '';${cursor}"),
            f("try", "Capturar una excepción",
                    "try {\n\t${cursor}\n} catch (Throwable $$${e}) {\n\terror_log($$${e}->getMessage());\n}"));

    static final List<Fragmento> SQL = List.of(
            f("update", "Cambiar filas que cumplen una condición",
                    "UPDATE ${tabla}\nSET ${columna} = ${valor}\nWHERE ${condicion};${cursor}"),
            f("delete", "Borrar filas que cumplen una condición", "DELETE FROM ${tabla}\nWHERE ${condicion};${cursor}"),
            f("create", "Crear una tabla con clave primaria",
                    "CREATE TABLE ${tabla} (\n\tid INTEGER PRIMARY KEY,\n\t${columna} ${tipo} NOT NULL${cursor}\n);"),
            f("join", "Unir dos tablas",
                    "SELECT ${columnas}\nFROM ${tabla1}\nJOIN ${tabla2} ON ${tabla2}.${clave} = ${tabla1}.id\nWHERE ${condicion};${cursor}"),
            f("index", "Índice para consultas más rápidas", "CREATE INDEX ${nombre} ON ${tabla} (${columna});${cursor}"));

    static final List<Fragmento> VUE = List.of(
            f("sfc", "Componente de Vue con script setup",
                    "<script setup>\nimport { ref } from 'vue';\n\nconst ${estado} = ref(${valorInicial});\n</script>\n\n<template>\n\t<div>${cursor}</div>\n</template>\n\n<style scoped>\n</style>"),
            f("vref", "Estado reactivo; requiere importar ref de vue", "const ${estado} = ref(${valorInicial});${cursor}"),
            f("computed", "Valor calculado; requiere importar computed de vue", "const ${valor} = computed(() => ${cursor});"),
            f("watch", "Reaccionar a un cambio; requiere importar watch de vue",
                    "watch(${origen}, (${nuevo}) => {\n\t${cursor}\n});"));

    static final List<Fragmento> SVELTE = List.of(
            f("sfc", "Componente de Svelte", "<script>\n\tlet ${estado} = ${valorInicial};\n</script>\n\n${cursor}\n\n<style>\n</style>"),
            f("each", "Repetir un bloque por elemento", "{#each ${elementos} as ${elemento}}\n\t${cursor}\n{/each}"),
            f("if", "Mostrar según una condición", "{#if ${condicion}}\n\t${cursor}\n{/if}"));
}
