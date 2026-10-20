package codice.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fragmentos con campos editables: ${nombre}, referencias repetidas y ${cursor}. */
public final class Fragmentos {
    public record Fragmento(String disparador, String descripcion, String plantilla) {
    }

    private static final List<Fragmento> MARCADO = List.of(
            new Fragmento("link", "Enlace con dirección y texto", "<a href=\"${url}\">${texto}</a>${cursor}"),
            new Fragmento("img", "Imagen con descripción alternativa",
                    "<img src=\"${ruta}\" alt=\"${descripcion}\" loading=\"lazy\">${cursor}"),
            new Fragmento("form", "Formulario con etiqueta y campo vinculados", """
                    <form action="${ruta}" method="post">
                    	<label for="${nombre}">${etiqueta}</label>
                    	<input id="${nombre}" name="${nombre}" type="text" required>
                    	<button type="submit">${enviar}</button>
                    	${cursor}
                    </form>"""),
            new Fragmento("nav", "Navegación con lista de enlaces", "<nav aria-label=\"${etiqueta}\">\n\t<ul>\n\t\t<li><a href=\"${url}\">${texto}</a></li>\n\t</ul>\n</nav>${cursor}"),
            new Fragmento("card", "Tarjeta con título y descripción", "<article class=\"${clase}\">\n\t<h2>${titulo}</h2>\n\t<p>${descripcion}</p>\n\t${cursor}\n</article>"),
            new Fragmento("tabla", "Tabla con encabezado y cuerpo", "<table>\n\t<thead>\n\t\t<tr><th>${columna1}</th><th>${columna2}</th></tr>\n\t</thead>\n\t<tbody>\n\t\t<tr><td>${valor1}</td><td>${valor2}</td></tr>\n\t</tbody>\n</table>${cursor}"),
            new Fragmento("picture", "Imagen distinta según el ancho de pantalla", "<picture>\n\t<source media=\"(min-width: 768px)\" srcset=\"${grande}\">\n\t<img src=\"${pequena}\" alt=\"${descripcion}\" loading=\"lazy\">\n</picture>${cursor}"),
            new Fragmento("video", "Vídeo con controles y una fuente", "<video controls preload=\"metadata\">\n\t<source src=\"${archivo}\" type=\"video/mp4\">\n</video>${cursor}"),
            new Fragmento("seo", "Etiquetas de descripción y redes sociales", "<meta name=\"description\" content=\"${descripcion}\">\n<meta property=\"og:title\" content=\"${titulo}\">\n<meta property=\"og:description\" content=\"${resumen}\">\n<meta property=\"og:image\" content=\"${imagen}\">${cursor}"),
            new Fragmento("script", "Script externo que no bloquea la página", "<script src=\"${ruta}\" defer></script>${cursor}"),
            new Fragmento("details", "Bloque que se despliega", "<details>\n\t<summary>${resumen}</summary>\n\t${cursor}\n</details>"),
            new Fragmento("dialog", "Diálogo modal con botón de cierre", "<dialog id=\"${identificador}\">\n\t<p>${mensaje}</p>\n\t<form method=\"dialog\">\n\t\t<button>${cerrar}</button>\n\t</form>\n\t${cursor}\n</dialog>"));

    private static final List<Fragmento> HTML = juntar(List.of(
            new Fragmento("html5", "Página HTML con título y diseño adaptable", """
                    <!DOCTYPE html>
                    <html lang="es">
                    <head>
                    	<meta charset="UTF-8">
                    	<meta name="viewport" content="width=device-width, initial-scale=1.0">
                    	<title>${titulo}</title>
                    </head>
                    <body>
                    	${cursor}
                    </body>
                    </html>""")), MARCADO);

    private static final List<Fragmento> BUCLES_JS = List.of(
            new Fragmento("log", "Escribir un valor en la consola", "console.log(${valor});${cursor}"),
            new Fragmento("forof", "Recorrer los valores de una colección", """
                    for (const ${elemento} of ${elementos}) {
                    	${cursor}
                    }"""));

    private static final List<Fragmento> JAVASCRIPT = juntar(List.of(
            new Fragmento("fn", "Función con nombre y parámetros", """
                    function ${nombre}(${parametros}) {
                    	${cursor}
                    }"""),
            new Fragmento("arrow", "Función flecha", """
                    const ${nombre} = (${parametros}) => {
                    	${cursor}
                    };"""),
            new Fragmento("async", "Función asíncrona", """
                    async function ${nombre}(${parametros}) {
                    	${cursor}
                    }""")), BUCLES_JS);

    private static final List<Fragmento> TYPESCRIPT = juntar(List.of(
            new Fragmento("fn", "Función con tipos de entrada y salida", """
                    function ${nombre}(${parametro}: ${tipo}): ${retorno} {
                    	${cursor}
                    }"""),
            new Fragmento("arrow", "Función flecha con tipos", """
                    const ${nombre} = (${parametro}: ${tipo}): ${retorno} => {
                    	${cursor}
                    };"""),
            new Fragmento("async", "Función asíncrona con tipo de respuesta", """
                    async function ${nombre}(${parametro}: ${tipo}): Promise<${retorno}> {
                    	${cursor}
                    }""")), BUCLES_JS);

    private static final List<Fragmento> REACT = List.of(
            new Fragmento("rfc", "Componente funcional de React", """
                    export default function ${Componente}() {
                    	return (
                    		<div>${cursor}</div>
                    	);
                    }"""),
            new Fragmento("useState", "Estado local; requiere importar useState de React",
                    "const [${estado}, ${actualizarEstado}] = useState(${valorInicial});${cursor}"),
            new Fragmento("useEffect", "Efecto con dependencias; requiere importar useEffect de React", """
                    useEffect(() => {
                    	${cursor}
                    }, [${dependencias}]);"""));

    private static final List<Fragmento> JSX = juntar(JAVASCRIPT, REACT);
    private static final List<Fragmento> TSX = juntar(TYPESCRIPT, REACT);

    private static final List<Fragmento> PYTHON = List.of(
            new Fragmento("def", "Definir una función", """
                    def ${nombre}(${parametros}):
                    	${cursor}"""),
            new Fragmento("for", "Recorrer una colección", """
                    for ${elemento} in ${elementos}:
                    	${cursor}"""),
            new Fragmento("if", "Condición con sangría", """
                    if ${condicion}:
                    	${cursor}"""));

    private static final List<Fragmento> JAVA = List.of(
            new Fragmento("main", "Punto de entrada de una aplicación Java", """
                    public static void main(String[] args) {
                    	${cursor}
                    }"""),
            new Fragmento("sout", "Escribir un valor en la consola", "System.out.println(${valor});${cursor}"),
            new Fragmento("fori", "Bucle con índice sincronizado", """
                    for (int ${i} = 0; ${i} < ${limite}; ${i}++) {
                    	${cursor}
                    }"""));

    private static final List<Fragmento> ESTILOS = List.of(
            new Fragmento("flex", "Distribución flexible con separación", """
                    display: flex;
                    align-items: center;
                    gap: ${espacio};
                    ${cursor}"""),
            new Fragmento("grid", "Cuadrícula con columnas de igual tamaño", """
                    display: grid;
                    grid-template-columns: repeat(${columnas}, minmax(0, 1fr));
                    gap: ${espacio};
                    ${cursor}"""));

    private static final List<Fragmento> MARKDOWN = List.of(
            new Fragmento("link", "Enlace con dirección y texto", "[${texto}](${url})${cursor}"),
            new Fragmento("img", "Imagen con descripción alternativa", "![${descripcion}](${ruta})${cursor}"),
            new Fragmento("table", "Tabla de dos columnas", """
                    | ${columna1} | ${columna2} |
                    | --- | --- |
                    | ${valor1} | ${valor2} |
                    ${cursor}"""),
            new Fragmento("task", "Tarea pendiente", "- [ ] ${tarea}${cursor}"));

    private static final List<Fragmento> XML = List.of(
            new Fragmento("tag", "Elemento con apertura y cierre sincronizados",
                    "<${elemento}>${cursor}</${elemento}>"),
            new Fragmento("attr", "Elemento con atributo y cierre sincronizado",
                    "<${elemento} ${atributo}=\"${valor}\">${cursor}</${elemento}>"));

    // TemplateCompletion interpreta $$ como un dólar literal, también ante un campo.
    private static final List<Fragmento> PHP = List.of(
            new Fragmento("fn", "Función PHP con parámetro", """
                    function ${nombre}($$${parametro}) {
                    	${cursor}
                    }"""),
            new Fragmento("foreach", "Recorrer los valores de un arreglo", """
                    foreach ($$${elementos} as $$${elemento}) {
                    	${cursor}
                    }"""),
            new Fragmento("escape", "Mostrar un valor escapando caracteres HTML",
                    "echo htmlspecialchars($$${valor}, ENT_QUOTES, 'UTF-8');${cursor}"));

    private static final List<Fragmento> SQL = List.of(
            new Fragmento("select", "Consulta con filtro", """
                    SELECT ${columnas}
                    FROM ${tabla}
                    WHERE ${condicion};${cursor}"""),
            new Fragmento("insert", "Insertar una fila con columnas explícitas", """
                    INSERT INTO ${tabla} (${columnas})
                    VALUES (${valores});${cursor}"""));

    private Fragmentos() {
    }

    private static final java.util.Map<Lenguaje, List<Fragmento>> CATALOGO = new java.util.EnumMap<>(Lenguaje.class);

    static {
        for (Lenguaje lenguaje : Lenguaje.values()) {
            CATALOGO.put(lenguaje, juntar(base(lenguaje), extra(lenguaje)));
        }
    }

    public static List<Fragmento> para(Lenguaje lenguaje) {
        return lenguaje == null ? List.of() : CATALOGO.get(lenguaje);
    }

    private static List<Fragmento> extra(Lenguaje lenguaje) {
        return switch (lenguaje) {
            case JAVASCRIPT -> FragmentosExtra.JS;
            case TYPESCRIPT -> juntar(FragmentosExtra.TS, FragmentosExtra.JS);
            case JSX -> juntar(FragmentosExtra.JS, FragmentosExtra.REACT);
            case TSX -> juntar(juntar(FragmentosExtra.TS, FragmentosExtra.JS), FragmentosExtra.REACT);
            case PYTHON -> FragmentosExtra.PYTHON;
            case JAVA -> FragmentosExtra.JAVA;
            case CSS, SASS, LESS -> FragmentosExtra.CSS;
            case MARKDOWN -> FragmentosExtra.MARKDOWN;
            case PHP -> FragmentosExtra.PHP;
            case SQL -> FragmentosExtra.SQL;
            case VUE -> FragmentosExtra.VUE;
            case SVELTE -> FragmentosExtra.SVELTE;
            default -> List.of();
        };
    }

    private static List<Fragmento> base(Lenguaje lenguaje) {
        return switch (lenguaje) {
            case HTML -> HTML;
            case VUE, SVELTE -> MARCADO;
            case JAVASCRIPT -> JAVASCRIPT;
            case TYPESCRIPT -> TYPESCRIPT;
            case JSX -> JSX;
            case TSX -> TSX;
            case PYTHON -> PYTHON;
            case JAVA -> JAVA;
            case CSS, SASS, LESS -> ESTILOS;
            case MARKDOWN -> MARKDOWN;
            case XML -> XML;
            case PHP -> PHP;
            case SQL -> SQL;
            default -> List.of();
        };
    }

    public static List<Fragmento> buscar(Lenguaje lenguaje, String prefijo) {
        if (prefijo == null || prefijo.isEmpty()) {
            return List.of();
        }
        String bajo = prefijo.toLowerCase(Locale.ROOT);
        return para(lenguaje).stream()
                .filter(fragmento -> fragmento.disparador().toLowerCase(Locale.ROOT).startsWith(bajo))
                .toList();
    }

    private static List<Fragmento> juntar(List<Fragmento> primeros, List<Fragmento> segundos) {
        List<Fragmento> todos = new ArrayList<>(primeros);
        todos.addAll(segundos);
        return List.copyOf(todos);
    }
}
