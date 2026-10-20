package codice.desafios;

import codice.desafios.Desafio.Caso;
import codice.desafios.Desafio.Nivel;
import java.util.List;

/** Los desafíos que vienen con Códice, de lo básico a lo experto. */
public final class Catalogo {
    private Catalogo() {
    }

    private static Caso c(String argumentos, String esperado) {
        return new Caso(argumentos, esperado);
    }

    public static final List<Desafio> TODOS = List.of(
            new Desafio("suma-pares", "Suma de pares", Nivel.BASICO, "Listas",
                    "Recibe una lista de números enteros y devuelve la suma de los que son pares.",
                    "suma_pares", "sumaPares", List.of("numeros"),
                    List.of(c("[[1, 2, 3, 4]]", "6"), c("[[]]", "0"), c("[[-2, 5, 8]]", "6"), c("[[7, 9]]", "0")),
                    "Un número es par si el resto de dividirlo por 2 es 0 (n % 2 == 0)."),
            new Desafio("invertir", "Texto al revés", Nivel.BASICO, "Textos",
                    "Recibe un texto y devuelve el mismo texto con las letras en orden inverso.",
                    "invertir", "invertir", List.of("texto"),
                    List.of(c("[\"hola\"]", "\"aloh\""), c("[\"\"]", "\"\""), c("[\"Códice\"]", "\"ecidóC\"")),
                    "Recorre el texto desde el final hasta el principio, o busca cómo invertir una lista."),
            new Desafio("fizzbuzz", "FizzBuzz", Nivel.BASICO, "Bucles",
                    "Devuelve una lista con los números del 1 al n como texto, pero los múltiplos de 3 son \"Fizz\",\n"
                            + "los de 5 son \"Buzz\" y los de ambos \"FizzBuzz\".",
                    "fizzbuzz", "fizzbuzz", List.of("n"),
                    List.of(c("[5]", "[\"1\", \"2\", \"Fizz\", \"4\", \"Buzz\"]"),
                            c("[15]", "[\"1\",\"2\",\"Fizz\",\"4\",\"Buzz\",\"Fizz\",\"7\",\"8\",\"Fizz\",\"Buzz\",\"11\",\"Fizz\",\"13\",\"14\",\"FizzBuzz\"]"),
                            c("[0]", "[]")),
                    "Pregunta primero por el múltiplo de 15; si no, el orden de los if te jugará en contra."),
            new Desafio("maximo", "El mayor, sin trampas", Nivel.BASICO, "Listas",
                    "Devuelve el número más grande de una lista no vacía, sin usar max() ni Math.max().",
                    "maximo", "maximo", List.of("numeros"),
                    List.of(c("[[3, 9, 2]]", "9"), c("[[-5, -2, -9]]", "-2"), c("[[7]]", "7")),
                    "Guarda el primero como «el mayor hasta ahora» y compáralo con cada uno de los demás."),
            new Desafio("palindromo", "¿Palíndromo?", Nivel.INTERMEDIO, "Textos",
                    "Devuelve verdadero si el texto se lee igual al derecho y al revés, sin contar espacios\n"
                            + "ni diferencias entre mayúsculas y minúsculas.",
                    "es_palindromo", "esPalindromo", List.of("texto"),
                    List.of(c("[\"Anita lava la tina\"]", "true"), c("[\"codice\"]", "false"), c("[\"\"]", "true"),
                            c("[\"Oso\"]", "true")),
                    "Primero limpia: quita los espacios y pasa todo a minúsculas. Luego compara con su versión invertida."),
            new Desafio("anagramas", "Anagramas", Nivel.INTERMEDIO, "Textos",
                    "Dos palabras son anagramas si tienen exactamente las mismas letras en otro orden.\n"
                            + "Devuelve verdadero si a y b lo son (sin distinguir mayúsculas).",
                    "son_anagramas", "sonAnagramas", List.of("a", "b"),
                    List.of(c("[\"roma\", \"amor\"]", "true"), c("[\"hola\", \"hilo\"]", "false"),
                            c("[\"Delira\", \"Lidera\"]", "true"), c("[\"ab\", \"abb\"]", "false")),
                    "Si ordenas las letras de cada palabra, los anagramas quedan iguales."),
            new Desafio("busqueda-binaria", "Búsqueda binaria", Nivel.INTERMEDIO, "Algoritmos",
                    "En una lista ordenada, devuelve la posición del objetivo o -1 si no está.\n"
                            + "Hazlo partiendo la lista por la mitad en cada paso: O(log n).",
                    "buscar", "buscar", List.of("lista", "objetivo"),
                    List.of(c("[[1, 3, 5, 7, 9], 7]", "3"), c("[[1, 3, 5], 4]", "-1"), c("[[], 1]", "-1"),
                            c("[[2, 4, 6, 8, 10, 12], 2]", "0")),
                    "Lleva dos índices, inicio y fin. Mira el del medio: si es menor que el objetivo, descarta la mitad izquierda."),
            new Desafio("frecuencias", "Contar palabras", Nivel.INTERMEDIO, "Diccionarios",
                    "Devuelve un diccionario (objeto) con cuántas veces aparece cada palabra del texto, en minúsculas.",
                    "frecuencias", "frecuencias", List.of("texto"),
                    List.of(c("[\"el gato y el perro\"]", "{\"el\": 2, \"gato\": 1, \"y\": 1, \"perro\": 1}"),
                            c("[\"Hola hola HOLA\"]", "{\"hola\": 3}"), c("[\"\"]", "{}")),
                    "Parte el texto por los espacios y ve sumando en un diccionario; cuidado con el texto vacío."),
            new Desafio("dos-sumas", "Dos números que suman", Nivel.AVANZADO, "Algoritmos",
                    "Devuelve las posiciones [i, j] (i < j) de los dos números que suman el objetivo.\n"
                            + "Siempre hay exactamente una respuesta. ¿Te atreves con O(n)?",
                    "dos_sumas", "dosSumas", List.of("numeros", "objetivo"),
                    List.of(c("[[2, 7, 11, 15], 9]", "[0, 1]"), c("[[3, 2, 4], 6]", "[1, 2]"), c("[[1, 5, 5], 10]", "[1, 2]")),
                    "Mientras recorres, guarda en un diccionario cada número y su posición; busca el que te falta."),
            new Desafio("parentesis", "Paréntesis equilibrados", Nivel.AVANZADO, "Pilas",
                    "Devuelve verdadero si cada (, [ y { del texto se cierra con su pareja y en el orden correcto.",
                    "equilibrados", "equilibrados", List.of("texto"),
                    List.of(c("[\"([]{})\"]", "true"), c("[\"(]\"]", "false"), c("[\"((\"]", "false"), c("[\"\"]", "true"),
                            c("[\"{[()()]}\"]", "true")),
                    "Usa una pila: al abrir, apila; al cerrar, la cima debe ser su pareja."),
            new Desafio("islas", "Contar islas", Nivel.AVANZADO, "Grafos",
                    "Recibe un mapa (lista de filas) con \"1\" para tierra y \"0\" para agua. Una isla es tierra unida\n"
                            + "arriba, abajo, izquierda o derecha. Devuelve cuántas islas hay.",
                    "contar_islas", "contarIslas", List.of("mapa"),
                    List.of(c("[[[\"1\",\"1\",\"0\"],[\"0\",\"1\",\"0\"],[\"0\",\"0\",\"1\"]]]", "2"),
                            c("[[[\"0\"]]]", "0"), c("[[[\"1\",\"0\",\"1\",\"0\",\"1\"]]]", "3")),
                    "Cuando encuentres tierra sin visitar, suma una isla y «húndela» entera con una búsqueda en profundidad o anchura."),
            new Desafio("camino-corto", "El camino más corto", Nivel.EXPERTO, "Grafos",
                    "Las aristas son [origen, destino, peso] y se pueden recorrer en ambos sentidos.\n"
                            + "Devuelve el peso mínimo para ir de inicio a fin, o -1 si no hay camino (Dijkstra).",
                    "camino_mas_corto", "caminoMasCorto", List.of("aristas", "inicio", "fin"),
                    List.of(c("[[[\"A\",\"B\",1],[\"B\",\"C\",2],[\"A\",\"C\",5]], \"A\", \"C\"]", "3"),
                            c("[[[\"A\",\"B\",4]], \"A\", \"Z\"]", "-1"), c("[[], \"A\", \"A\"]", "0"),
                            c("[[[\"A\",\"B\",7],[\"A\",\"C\",9],[\"A\",\"F\",14],[\"B\",\"C\",10],[\"B\",\"D\",15],[\"C\",\"D\",11],"
                                    + "[\"C\",\"F\",2],[\"D\",\"E\",6],[\"E\",\"F\",9]], \"A\", \"E\"]", "20")),
                    "Guarda la mejor distancia conocida a cada nodo y expande siempre el más cercano sin visitar."));

    public static Desafio porId(String id) {
        for (Desafio d : TODOS) {
            if (d.id().equals(id)) {
                return d;
            }
        }
        return null;
    }
}
