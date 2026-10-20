package codice.radar;

/** Lo que el Radar sabe detectar, con la explicación pensada para quien está aprendiendo. */
public enum Regla {
    SECRETO(Gravedad.ALERTA, "Posible secreto en el código",
            "Una clave, contraseña o token escrito en un archivo termina en el historial de Git y lo ve cualquiera con acceso al repositorio, aunque lo borres después.",
            "Pásalo a una variable de entorno (por ejemplo process.env.MI_CLAVE) o a un archivo .env que no se sube. Si ya se subió, cambia la clave: ya no es secreta."),
    CATCH_VACIO(Gravedad.AVISO, "Error tragado en silencio",
            "Un catch (o except) vacío esconde el fallo: el programa sigue como si nada y luego falla en otro sitio, mucho más difícil de entender.",
            "Como mínimo registra el error (console.error, logger). Mejor: decide qué hacer: reintentar, avisar a quien usa la app o dejar que el error suba."),
    FUNCION_LARGA(Gravedad.AVISO, "Función demasiado larga",
            "Una función larga hace varias cosas a la vez: cuesta leerla, probarla y cambiarla sin romper algo.",
            "Busca bloques con un comentario o una línea en blanco que expliquen «un paso» y pásalos a funciones con nombre claro."),
    COMPLEJIDAD(Gravedad.AVISO, "Demasiadas ramas",
            "Cada if, for, while, case o && suma un camino distinto. Con muchos caminos nadie puede probarlos todos.",
            "Sal pronto con retornos tempranos (if (!x) return), reparte la lógica en funciones pequeñas o cambia cadenas de if por una tabla de opciones."),
    ANIDACION(Gravedad.AVISO, "Bloques metidos unos dentro de otros",
            "Un if dentro de un for dentro de un if… obliga a recordar muchas condiciones a la vez, y ahí se cuelan los errores.",
            "Invierte las condiciones para salir antes (cláusulas de guarda) y saca el bloque interior a su propia función."),
    ARCHIVO_GRANDE(Gravedad.AVISO, "Archivo muy grande",
            "Un archivo con miles de líneas mezcla responsabilidades: es lento de abrir, difícil de navegar y fuente de conflictos al trabajar en equipo.",
            "Divídelo por responsabilidad: un archivo por componente, por servicio o por tipo de dato."),
    PENDIENTE(Gravedad.INFO, "Pendiente anotado (TODO / FIXME)",
            "Los pendientes que nadie revisa se vuelven deuda olvidada. FIXME y HACK suelen señalar algo que se sabe que está mal.",
            "Conviértelo en una tarea con dueño y fecha en tu pizarra, o resuélvelo. Si ya no aplica, borra la nota."),
    DEPURACION(Gravedad.INFO, "Resto de depuración",
            "Los console.log, print o var_dump que quedan ensucian la salida y a veces filtran datos que no deberían verse.",
            "Quítalo antes de subir, o cámbialo por un registro con nivel (debug, info) que se pueda apagar."),
    IGUALDAD_FLOJA(Gravedad.INFO, "Comparación con == en JavaScript",
            "== convierte los tipos antes de comparar: 0 == '' y '1' == 1 son verdaderos. Eso produce errores raros.",
            "Usa === y !== para comparar valor y tipo. (Comparar con == null para cubrir null y undefined sí es una costumbre aceptada.)"),
    VAR_ANTIGUO(Gravedad.INFO, "var en lugar de let o const",
            "var tiene un alcance confuso (toda la función) y se puede redeclarar sin aviso.",
            "Usa const por defecto y let si el valor cambia."),
    LINEA_LARGA(Gravedad.INFO, "Línea larguísima",
            "Las líneas muy largas obligan a desplazarse en horizontal y esconden lo importante.",
            "Parte la expresión en varias líneas o extrae partes a variables con nombre.");

    public enum Gravedad {
        INFO("Leve"), AVISO("Atención"), ALERTA("Importante");

        public final String etiqueta;

        Gravedad(String etiqueta) {
            this.etiqueta = etiqueta;
        }
    }

    public final Gravedad gravedadBase;
    public final String titulo;
    public final String porQue;
    public final String comoArreglar;

    Regla(Gravedad gravedadBase, String titulo, String porQue, String comoArreglar) {
        this.gravedadBase = gravedadBase;
        this.titulo = titulo;
        this.porQue = porQue;
        this.comoArreglar = comoArreglar;
    }
}
