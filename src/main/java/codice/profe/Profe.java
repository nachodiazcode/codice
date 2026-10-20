package codice.profe;

import codice.editor.Lenguaje;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Clases del taller. Mira el archivo y dice el paso que falta.
 * No llama a la red: la pregunta libre, si hace falta, la resuelve la ventana.
 */
public final class Profe {
    public record Clase(String id, String titulo, int indice, int total,
                        String voz, String ejemplo, boolean lista) {
    }

    private record Paso(String titulo, String voz, String ejemplo, String senal) {
    }

    private record Leccion(String id, String cierre, List<Paso> pasos) {
    }

    private static final Pattern SECRETO = Pattern.compile(
            "(?i)\\b(api[_-]?key|apikey|secret|password|token)\\b\\s*[:=]\\s*['\\\"][^'\\\"]{6,}['\\\"]");
    private static final Pattern CATCH_VACIO = Pattern.compile(
            "(?s)catch\\s*(\\([^)]*\\))?\\s*\\{\\s*\\}");
    private static final Pattern EXCEPT_VACIO = Pattern.compile(
            "(?i)except\\b[^:\\n]*:\\s*(pass|\\.\\.\\.)\\b");

    private static final Leccion API_JS = new Leccion("api-js",
            "Ya está. Tienes dirección, espera, estado, JSON y un catch que explica el fallo. Así se conecta una API.",
            List.of(
                    paso("La dirección",
                            "Primero la dirección, no el código. ¿A qué URL llamas y qué dato esperas de vuelta? Guárdala en una constante con un nombre claro.",
                            "const direccion = \"https://api.ejemplo.com/libros\";",
                            "https://|http://|/api"),
                    paso("Pide y espera",
                            "Ahora pide y espera. fetch sale a buscar, y await se queda hasta que el servidor contesta. Si olvidas await, respuesta no es el dato: es una promesa a medio camino. La función tiene que ser async.",
                            "const respuesta = await fetch(direccion);",
                            "await&fetch|.then(|axios.|xmlhttprequest"),
                    paso("Mira si salió bien",
                            "Que haya llegado algo no significa que haya salido bien. Un 404 también llega. respuesta.ok es verdadero solo si el estado está entre 200 y 299. Si no, detente y di qué pasó.",
                            "if (!respuesta.ok) {\n  throw new Error(\"La API respondió \" + respuesta.status);\n}",
                            ".ok|respuesta.status|response.status"),
                    paso("Lee el JSON",
                            "El cuerpo llega como texto. await respuesta.json() lo convierte en un objeto que ya puedes usar. También se espera: leer el JSON es otra ida.",
                            "const datos = await respuesta.json();",
                            ".json(|.data"),
                    paso("Usa el dato",
                            "El dato tiene que servir para algo. Muéstralo, devuélvelo o guárdalo en la pantalla. Una variable que nadie lee no es un programa.",
                            "console.log(datos);",
                            "console.log|return|textcontent|innertext|setstate|setdatos|setdata"),
                    paso("Atrapa el fallo",
                            "Si no hay red, fetch lanza y el programa se corta. Envuelve la llamada en try. En el catch, explica el fallo con una frase. Un catch vacío esconde el problema.",
                            "try {\n  const respuesta = await fetch(direccion);\n  if (!respuesta.ok) {\n    throw new Error(\"La API respondió \" + respuesta.status);\n  }\n  const datos = await respuesta.json();\n  console.log(datos);\n} catch (error) {\n  console.error(\"No pude conectar.\", error);\n}",
                            "catch")));

    private static final Leccion API_JAVA = new Leccion("api-java",
            "Ya está. Cliente, pedido, envío, estado y un catch con mensaje. Así se conecta una API en Java.",
            List.of(
                    paso("El cliente",
                            "En Java moderno el cliente se crea una vez y se reutiliza. HttpClient no abre la página: solo prepara el viaje.",
                            "HttpClient cliente = HttpClient.newHttpClient();",
                            "httpclient|httpurlconnection|openconnection"),
                    paso("El pedido",
                            "Arma el pedido con la dirección. GET trae datos. Si vas a enviar JSON, usa POST y di que el cuerpo es JSON.",
                            "HttpRequest pedido = HttpRequest.newBuilder()\n    .uri(URI.create(\"https://api.ejemplo.com/libros\"))\n    .GET()\n    .build();",
                            "httprequest|uri.create|new url"),
                    paso("Envía y lee",
                            "send hace la llamada y espera. BodyHandlers.ofString() te deja el cuerpo en un String. Sin eso, la respuesta sigue cerrada.",
                            "HttpResponse<String> respuesta = cliente.send(\n    pedido, HttpResponse.BodyHandlers.ofString());",
                            ".send(|getinputstream|bodyhandlers"),
                    paso("El estado",
                            "Mira el estado antes de fiarte del cuerpo. 200 está bien. 404 y 500 también son respuestas, y hay que tratarlas.",
                            "if (respuesta.statusCode() != 200) {\n    throw new IOException(\"La API respondió \" + respuesta.statusCode());\n}",
                            "statuscode|getresponsecode"),
                    paso("Atrapa el fallo",
                            "send lanza IOException si la red falla. Un try, y en el catch una frase que diga qué pasó.",
                            "try {\n    HttpResponse<String> respuesta = cliente.send(\n        pedido, HttpResponse.BodyHandlers.ofString());\n} catch (IOException error) {\n    System.out.println(\"No pude conectar. \" + error.getMessage());\n}",
                            "catch")));

    private static final Leccion API_PHP = new Leccion("api-php",
            "Ya está. Llamada, error, estado, cuerpo y JSON. En WordPress el viaje se hace con wp_remote_get.",
            List.of(
                    paso("La llamada",
                            "En WordPress no salgas a internet con file_get_contents. wp_remote_get habla con la API y el sitio controla el tiempo de espera. En PHP pelado, la misma idea es curl.",
                            "$respuesta = wp_remote_get(\"https://api.ejemplo.com/libros\");",
                            "wp_remote_get|wp_remote_post|curl_init|file_get_contents"),
                    paso("¿Falló el viaje?",
                            "Antes de leer el cuerpo, pregunta si la llamada falló. Con wp_remote_get eso es is_wp_error. Con curl, mira curl_error. Si file_get_contents devolvió false, no hay cuerpo.",
                            "if (is_wp_error($respuesta)) {\n    return $respuesta->get_error_message();\n}",
                            "is_wp_error|curl_error"),
                    paso("El estado",
                            "Un cuerpo puede traer un error escrito en JSON. Mira el código y sigue solo si está entre 200 y 299.",
                            "$codigo = wp_remote_retrieve_response_code($respuesta);\nif ($codigo < 200 || $codigo >= 300) {\n    return \"La API respondió \" . $codigo;\n}",
                            "wp_remote_retrieve_response_code|curl_getinfo"),
                    paso("El cuerpo",
                            "La respuesta trae cabeceras y cuerpo. El dato está en el cuerpo. wp_remote_retrieve_body te lo entrega en un string.",
                            "$cuerpo = wp_remote_retrieve_body($respuesta);",
                            "wp_remote_retrieve_body|curl_exec"),
                    paso("El JSON",
                            "Ese string todavía no es un arreglo. json_decode lo convierte. El segundo argumento en true te da un arreglo asociativo, más fácil de leer.",
                            "$datos = json_decode($cuerpo, true);",
                            "json_decode")));

    private static final Leccion API_PYTHON = new Leccion("api-python",
            "Ya está. Pedido con timeout, estado, JSON y un except que cuenta el fallo. Así se conecta una API en Python.",
            List.of(
                    paso("Pide, con un límite",
                            "requests.get sale a buscar. Pon un timeout: sin él, el programa puede quedarse esperando para siempre.",
                            "respuesta = requests.get(\"https://api.ejemplo.com/libros\", timeout=10)",
                            "requests.get|requests.post|urlopen"),
                    paso("El estado",
                            "raise_for_status corta si el estado no es 2xx. Así no tratas un error como si fuera la lista de libros.",
                            "respuesta.raise_for_status()",
                            "raise_for_status|status_code"),
                    paso("El JSON",
                            "respuesta.json() convierte el cuerpo en un diccionario o una lista. Si el servidor no mandó JSON, aquí se avisa.",
                            "datos = respuesta.json()",
                            ".json()"),
                    paso("Atrapa el fallo",
                            "La red falla. Un except requests.RequestException atrapa el corte y te deja decir qué pasó.",
                            "try:\n    respuesta = requests.get(direccion, timeout=10)\n    respuesta.raise_for_status()\n    datos = respuesta.json()\nexcept requests.RequestException as error:\n    print(\"No pude conectar.\", error)",
                            "except")));

    private static final List<Leccion> CLASES = List.of(API_JS, API_JAVA, API_PHP, API_PYTHON);

    private Profe() {
    }

    public static Clase mirar(Lenguaje lenguaje, String texto) {
        String crudo = texto == null ? "" : texto;
        if (crudo.length() > 20_000) {
            crudo = crudo.substring(0, 20_000);
        }
        if (crudo.isBlank()) {
            return bienvenida();
        }
        String bajo = crudo.toLowerCase(Locale.ROOT);
        if (SECRETO.matcher(crudo).find()) {
            return suelto("consejo-secreto", "La clave no va aquí",
                    "Esa clave está escrita en el archivo. Quien copie el proyecto se la lleva. Léela de una variable de entorno y deja este archivo fuera del repositorio.",
                    "");
        }
        if (CATCH_VACIO.matcher(crudo).find() || EXCEPT_VACIO.matcher(crudo).find()) {
            return suelto("consejo-catch", "No tapes el error",
                    "Hay un catch vacío, o un except que solo dice pass. El error ocurrió y el programa lo tapó. Escribe qué falló y qué puede hacer la persona.",
                    "catch (error) {\n  console.error(\"No pude conectar.\", error);\n}");
        }
        Leccion api = detectarApi(lenguaje, bajo);
        Clase claseApi = api == null ? null : avanzar(api, bajo);
        if (claseApi != null && !claseApi.lista()) {
            return claseApi;
        }
        if (bajo.contains("innerhtml")) {
            return suelto("consejo-html", "Cuidado con innerHTML",
                    "innerHTML mete HTML crudo. Si ese texto viene de una API o de quien usa la página, puede colarse un script. Cuando solo quieres mostrar texto, usa textContent.",
                    "elemento.textContent = datos.titulo;");
        }
        if (funcionLarga(crudo)) {
            return suelto("consejo-larga", "Parte esta función",
                    "Esta función ya pasa de cuarenta líneas. Parte el trabajo: una pide, otra revisa, otra muestra. Cada una se puede leer de un vistazo y se puede probar sola.",
                    "");
        }
        if (esWeb(lenguaje) && Pattern.compile("\\bvar\\b").matcher(bajo).find()) {
            return suelto("consejo-var", "Deja var",
                    "var no se queda en el bloque donde la declaras. Usa const. Si el valor va a cambiar, usa let.",
                    "const direccion = \"https://api.ejemplo.com/libros\";");
        }
        if (claseApi != null) {
            return claseApi;
        }
        return seguimiento();
    }

    public static Clase responder(String pregunta, Lenguaje lenguaje) {
        if (pregunta == null || pregunta.isBlank()) {
            return null;
        }
        String q = normalizar(pregunta);
        if (q.contains("wordpress") || q.contains("wp_remote")) {
            return en(API_PHP.id, 0);
        }
        if (q.contains("python") || q.contains("requests")) {
            return en(API_PYTHON.id, 0);
        }
        if (q.contains("httpclient") || palabra(q, "java")) {
            return en(API_JAVA.id, 0);
        }
        if (palabra(q, "php") || q.contains("curl")) {
            return en(API_PHP.id, 0);
        }
        if (q.contains("api") || q.contains("fetch") || q.contains("axios") || q.contains("conect")
                || q.contains("endpoint") || q.contains("http") || q.contains("paso a paso")) {
            return en(leccionApi(lenguaje).id, 0);
        }
        if (q.contains("await") || q.contains("promesa") || q.contains("async")) {
            return suelto("consejo-await", "Esperar la respuesta",
                    "await pausa la función hasta que la promesa termina. Esa función tiene que ser async. Sin await sigues de largo y usas la respuesta antes de que exista.",
                    "async function cargar() {\n  const respuesta = await fetch(direccion);\n}");
        }
        if (q.contains("json")) {
            return suelto("consejo-json", "Qué es el JSON",
                    "JSON es texto con forma de dato: objetos, listas, números y cadenas. No lo armes pegando strings. Pídele al lenguaje que lo lea.",
                    "const datos = await respuesta.json();\n$datos = json_decode($cuerpo, true);\ndatos = respuesta.json()");
        }
        if (q.contains("error") || q.contains("catch") || q.contains("try") || q.contains("fall")
                || q.contains("excepcion")) {
            return suelto("consejo-error", "Cuando algo falla",
                    "try dice: intenta esto. catch dice: si falla, haz esto otro. El catch tiene que contar qué pasó. Vacío, solo esconde el fallo.",
                    "try {\n  const datos = await cargar();\n} catch (error) {\n  console.error(\"No pude conectar.\", error);\n}");
        }
        if (q.contains("nombre") || q.contains("variable") || q.contains("legible") || q.contains("funcion")) {
            return suelto("consejo-nombre", "Ponle nombre a la cosa",
                    "Un nombre dice qué guarda la variable. direccion se entiende. x no. Una función hace una cosa, y su nombre es esa cosa: cargarLibros, no procesar.",
                    "const direccion = \"https://api.ejemplo.com/libros\";");
        }
        if (q.contains("innerhtml") || q.contains("seguridad")) {
            return suelto("consejo-html", "Cuidado con innerHTML",
                    "innerHTML mete HTML crudo. Si el texto viene de afuera, puede colarse un script. Para mostrar texto, textContent.",
                    "elemento.textContent = datos.titulo;");
        }
        return null;
    }

    public static Clase en(String id, int indice) {
        Leccion leccion = buscar(id);
        if (leccion == null) {
            return bienvenida();
        }
        if (indice >= leccion.pasos.size()) {
            return lista(leccion);
        }
        Paso paso = leccion.pasos.get(Math.max(0, indice));
        return new Clase(leccion.id, paso.titulo, Math.max(0, indice), leccion.pasos.size(),
                paso.voz, paso.ejemplo, false);
    }

    public static Clase sinClave() {
        return suelto("sin-clave", "Seguimos en el taller",
                "Esa no está en la clase de hoy, y no hay clave de IA. Igual puedo enseñarte: cómo conectar una API, leer el JSON y atrapar el error. Escríbeme «cómo me conecto a una API».",
                "");
    }

    public static Clase desdeIa(String texto) {
        String voz = texto == null || texto.isBlank()
                ? "La IA no contestó. Pregúntame cómo conectar una API y lo vemos aquí."
                : texto.trim();
        return suelto("ia", "El profe", voz, "");
    }

    private static Clase bienvenida() {
        return suelto("bienvenida", "El profe",
                "Estoy aquí abajo. Escribe y te digo el siguiente paso. Si vas a conectar una API, pregúntame «cómo me conecto a una API» o empieza por la dirección: te llevo de la mano.",
                "");
    }

    private static Clase seguimiento() {
        return suelto("seguimiento", "El profe",
                "Sigo lo que escribes. Cuando aparezca una llamada a una API, abro la clase en el paso que te falta. También puedes preguntarme abajo.",
                "");
    }

    private static Clase suelto(String id, String titulo, String voz, String ejemplo) {
        return new Clase(id, titulo, 0, 1, voz, ejemplo, false);
    }

    private static Clase avanzar(Leccion leccion, String bajo) {
        for (int i = 0; i < leccion.pasos.size(); i++) {
            if (!cumple(bajo, leccion.pasos.get(i).senal)) {
                Paso paso = leccion.pasos.get(i);
                return new Clase(leccion.id, paso.titulo, i, leccion.pasos.size(), paso.voz, paso.ejemplo, false);
            }
        }
        return lista(leccion);
    }

    private static Clase lista(Leccion leccion) {
        return new Clase(leccion.id, "Clase lista", leccion.pasos.size(), leccion.pasos.size(),
                leccion.cierre, "", true);
    }

    private static Leccion detectarApi(Lenguaje lenguaje, String bajo) {
        boolean php = contiene(bajo, "wp_remote_get", "wp_remote_post", "curl_init", "curl_exec");
        boolean java = contiene(bajo, "httpclient", "httpurlconnection", "openconnection");
        boolean python = contiene(bajo, "requests.get", "requests.post", "urlopen");
        boolean web = contiene(bajo, "fetch(", "axios", "xmlhttprequest");
        if (lenguaje == Lenguaje.PHP && php) {
            return API_PHP;
        }
        if (lenguaje == Lenguaje.JAVA && java) {
            return API_JAVA;
        }
        if (lenguaje == Lenguaje.PYTHON && python) {
            return API_PYTHON;
        }
        if (web && (lenguaje == null || esWeb(lenguaje) || lenguaje == Lenguaje.TEXTO)) {
            return API_JS;
        }
        if (php) {
            return API_PHP;
        }
        if (java) {
            return API_JAVA;
        }
        if (python) {
            return API_PYTHON;
        }
        if (web) {
            return API_JS;
        }
        return null;
    }

    private static Leccion leccionApi(Lenguaje lenguaje) {
        if (lenguaje == Lenguaje.JAVA) {
            return API_JAVA;
        }
        if (lenguaje == Lenguaje.PHP) {
            return API_PHP;
        }
        if (lenguaje == Lenguaje.PYTHON) {
            return API_PYTHON;
        }
        return API_JS;
    }

    private static Leccion buscar(String id) {
        for (Leccion leccion : CLASES) {
            if (leccion.id.equals(id)) {
                return leccion;
            }
        }
        return null;
    }

    static boolean cumple(String bajo, String senal) {
        if (senal == null || senal.isBlank() || bajo == null) {
            return false;
        }
        for (String opcion : senal.split("\\|")) {
            boolean ok = true;
            for (String parte : opcion.split("&")) {
                if (!bajo.contains(parte.trim().toLowerCase(Locale.ROOT))) {
                    ok = false;
                    break;
                }
            }
            if (ok && !opcion.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static boolean contiene(String bajo, String... partes) {
        for (String parte : partes) {
            if (bajo.contains(parte)) {
                return true;
            }
        }
        return false;
    }

    private static boolean esWeb(Lenguaje lenguaje) {
        return lenguaje == Lenguaje.JAVASCRIPT || lenguaje == Lenguaje.TYPESCRIPT
                || lenguaje == Lenguaje.JSX || lenguaje == Lenguaje.TSX
                || lenguaje == Lenguaje.VUE || lenguaje == Lenguaje.SVELTE
                || lenguaje == Lenguaje.HTML;
    }

    private static boolean funcionLarga(String texto) {
        String[] lineas = texto.split("\n", -1);
        int profundidad = 0;
        int base = 0;
        int inicio = -1;
        for (int i = 0; i < lineas.length; i++) {
            String linea = lineas[i];
            String recorte = linea.stripLeading();
            if (inicio < 0 && firma(recorte)) {
                inicio = i;
                base = profundidad;
            }
            for (int k = 0; k < linea.length(); k++) {
                char c = linea.charAt(k);
                if (c == '{') {
                    profundidad++;
                } else if (c == '}') {
                    profundidad--;
                }
            }
            if (inicio >= 0 && i > inicio && profundidad <= base && linea.indexOf('}') >= 0) {
                if (i - inicio >= 40) {
                    return true;
                }
                inicio = -1;
            } else if (inicio >= 0 && i > inicio && !recorte.isEmpty()
                    && !linea.startsWith(" ") && !linea.startsWith("\t")
                    && !recorte.startsWith("#") && !recorte.startsWith("//")) {
                if (i - inicio >= 40) {
                    return true;
                }
                inicio = firma(recorte) ? i : -1;
                base = profundidad;
            }
        }
        return inicio >= 0 && lineas.length - inicio >= 40;
    }

    private static boolean firma(String recorte) {
        if (!recorte.contains("(")) {
            return false;
        }
        return recorte.startsWith("function ")
                || recorte.startsWith("def ")
                || recorte.startsWith("async function ")
                || recorte.contains(" function ")
                || recorte.startsWith("public ")
                || recorte.startsWith("private ")
                || recorte.startsWith("protected ");
    }

    private static String normalizar(String texto) {
        String n = java.text.Normalizer.normalize(texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT);
    }

    private static boolean palabra(String texto, String buscada) {
        return Pattern.compile("\\b" + Pattern.quote(buscada) + "\\b").matcher(texto).find();
    }

    private static Paso paso(String titulo, String voz, String ejemplo, String senal) {
        return new Paso(titulo, voz, ejemplo, senal);
    }
}
