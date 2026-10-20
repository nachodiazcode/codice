package codice.arquitectura;

/**
 * Los patrones (y anti-patrones) que Códice reconoce, con lo justo para aprenderlos: qué son, cuándo
 * convienen y qué cuidar. El texto es corto a propósito: se lee en la ventana, al lado del código real.
 */
public enum Patron {
    // ---------------------------------------------------------------- creacionales
    SINGLETON("Singleton", Categoria.CREACIONAL,
            "Una clase que tiene una sola instancia y la entrega siempre igual.",
            "Para algo que de verdad es único: un motor, una conexión o un registro global.",
            "Es estado global escondido: complica las pruebas. Si puedes, pásalo por el constructor."),
    FABRICA("Fábrica estática", Categoria.CREACIONAL,
            "Métodos estáticos con nombre que crean el objeto: Nota.nueva(…), Almacen.enMemoria().",
            "Cuando hay varias formas de crear algo y un nombre dice más que un constructor.",
            "Si las fábricas se multiplican, quizás falta un Builder."),
    BUILDER("Builder", Categoria.CREACIONAL,
            "Se arma el objeto paso a paso con métodos encadenados y al final se llama build().",
            "Objetos con muchos parámetros opcionales: evita constructores de 8 argumentos.",
            "Para objetos simples es ceremonia de más; un record basta."),
    // ---------------------------------------------------------------- estructurales
    FACHADA("Fachada (Facade)", Categoria.ESTRUCTURAL,
            "Una clase que esconde un sistema complicado (procesos, red, base de datos) tras métodos simples.",
            "Para que el resto del código no sepa de comandos, HTTP ni SQL.",
            "Si crece sin control se vuelve un objeto dios: divídela por tema."),
    DECORADOR("Decorador", Categoria.ESTRUCTURAL,
            "Envuelve un objeto que cumple la misma interfaz y le agrega algo (caché, registro, reintentos).",
            "Para sumar comportamiento sin tocar la clase original ni heredar.",
            "Muchas capas envueltas cuestan de depurar: nómbralas bien."),
    ADAPTADOR("Adaptador", Categoria.ESTRUCTURAL,
            "Traduce la interfaz de una pieza a la que espera tu código.",
            "Al integrar librerías o servicios externos sin ensuciar tu dominio.",
            "Mantenlo delgado: si tiene lógica de negocio, está haciendo dos cosas."),
    REPOSITORIO("Repositorio", Categoria.ESTRUCTURAL,
            "Guarda y carga objetos del dominio escondiendo si viven en archivos, memoria o una base.",
            "Para cambiar el almacenamiento (o usar uno en memoria en las pruebas) sin tocar la lógica.",
            "Que no se convierta en un cajón de consultas sueltas."),
    VALOR("Objeto valor (record)", Categoria.ESTRUCTURAL,
            "Datos inmutables que se comparan por su contenido: un record, una data class.",
            "Para casi todo dato del dominio: no cambia por sorpresa y es seguro entre hilos.",
            "Si necesita cambiar todo el tiempo, quizás es una entidad y no un valor."),
    // ---------------------------------------------------------------- de comportamiento
    OBSERVADOR("Observer", Categoria.COMPORTAMIENTO,
            "Un objeto avisa a quienes se suscribieron cuando algo cambia.",
            "Para desacoplar: quien cambia no necesita saber quién escucha.",
            "Recuerda desuscribir: los oyentes olvidados son fugas de memoria."),
    COMANDO("Command", Categoria.COMPORTAMIENTO,
            "Una acción convertida en objeto: se puede guardar, listar, asignar a un atajo o deshacer.",
            "Menús, paletas de comandos, atajos y deshacer/rehacer.",
            "No envuelvas cada llamada: úsalo donde la acción viaja o se repite."),
    ESTRATEGIA("Strategy", Categoria.COMPORTAMIENTO,
            "Una interfaz con varias implementaciones intercambiables: se elige cuál usar en ejecución.",
            "Cuando hay un if/switch que crece con cada variante nueva (abierto/cerrado de SOLID).",
            "Con una sola implementación es una interfaz de más."),
    PLANTILLA("Template Method", Categoria.COMPORTAMIENTO,
            "Una clase abstracta fija los pasos de un algoritmo y las hijas completan los que faltan.",
            "Procesos con la misma forma y detalles distintos.",
            "La herencia ata fuerte: muchas veces una Strategy es más flexible."),
    INYECCION("Inyección de dependencias", Categoria.COMPORTAMIENTO,
            "La clase recibe por el constructor las interfaces que necesita en vez de crearlas.",
            "Siempre que puedas: es la D de SOLID y hace todo fácil de probar.",
            "Sin un contenedor, el armado vive en un solo lugar (la raíz de composición)."),
    // ---------------------------------------------------------------- anti-patrones
    OBJETO_DIOS("Objeto dios", Categoria.ANTIPATRON,
            "Una clase que sabe y hace demasiado: cientos de métodos, miles de líneas.",
            "Nunca a propósito. Aparece cuando todo se conecta «por mientras» en el mismo lugar.",
            "Divídela por responsabilidad (S de SOLID): módulos, servicios o presentadores."),
    DUPLICADO("Código duplicado", Categoria.ANTIPATRON,
            "El mismo método copiado en varios archivos.",
            "Nunca: un arreglo en una copia deja las otras con el error.",
            "Llévalo a una utilidad común y llámala desde todos lados."),
    PARAMETROS("Demasiados parámetros", Categoria.ANTIPATRON,
            "Métodos o constructores con 7 o más parámetros.",
            "Señal de que faltan objetos: agrupa los que viajan juntos.",
            "Un record de parámetros o un Builder lo ordenan."),
    TIPOS_A_MANO("Preguntar el tipo a mano", Categoria.ANTIPATRON,
            "Cadenas de instanceof o switch por tipo para decidir qué hacer.",
            "Cada tipo nuevo obliga a tocar este código (rompe abierto/cerrado).",
            "Mueve el comportamiento a cada tipo (polimorfismo) o usa una Strategy.");

    public enum Categoria {
        CREACIONAL("Creacional"), ESTRUCTURAL("Estructural"), COMPORTAMIENTO("Comportamiento"),
        ANTIPATRON("Anti-patrón");

        public final String nombre;

        Categoria(String nombre) {
            this.nombre = nombre;
        }
    }

    public final String nombre;
    public final Categoria categoria;
    public final String que;
    public final String cuando;
    public final String cuidado;

    Patron(String nombre, Categoria categoria, String que, String cuando, String cuidado) {
        this.nombre = nombre;
        this.categoria = categoria;
        this.que = que;
        this.cuando = cuando;
        this.cuidado = cuidado;
    }

    public boolean antipatron() {
        return categoria == Categoria.ANTIPATRON;
    }
}
