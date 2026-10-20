package codice.editor;

/**
 * Decide cuánto adorno aguanta un archivo. Plegado, mapa y marcas de ocurrencias recorren el documento
 * entero en cada cambio: con un archivo grande hacen que escribir se sienta pegajoso.
 */
public final class Rendimiento {
    public enum Nivel {
        /** Todo encendido. */
        NORMAL("", true, true, true),
        /** Sin plegado, mapa ni marcas; el color de sintaxis se queda. */
        LIVIANO("modo liviano", false, false, true),
        /** Texto plano: ni siquiera se colorea. */
        MINIMO("modo mínimo", false, false, false);

        public final String etiqueta;
        public final boolean plegado;
        public final boolean mapa;
        public final boolean colorear;

        Nivel(String etiqueta, boolean plegado, boolean mapa, boolean colorear) {
            this.etiqueta = etiqueta;
            this.plegado = plegado;
            this.mapa = mapa;
            this.colorear = colorear;
        }

        public boolean recortado() {
            return this != NORMAL;
        }
    }

    public static final int LIVIANO_CARACTERES = 1_500_000;
    public static final int LIVIANO_LINEAS = 40_000;
    public static final int LIVIANO_LINEA_LARGA = 4_000;
    public static final int MINIMO_CARACTERES = 8_000_000;
    public static final int MINIMO_LINEA_LARGA = 60_000;

    private Rendimiento() {
    }

    public static Nivel evaluar(CharSequence texto) {
        if (texto == null) {
            return Nivel.NORMAL;
        }
        int largo = texto.length();
        if (largo >= MINIMO_CARACTERES) {
            return Nivel.MINIMO;
        }
        if (largo < LIVIANO_LINEA_LARGA) {
            return Nivel.NORMAL;
        }
        int lineas = 1;
        int actual = 0;
        int masLarga = 0;
        for (int i = 0; i < largo; i++) {
            if (texto.charAt(i) == '\n') {
                lineas++;
                masLarga = Math.max(masLarga, actual);
                actual = 0;
            } else {
                actual++;
            }
        }
        masLarga = Math.max(masLarga, actual);
        return evaluar(largo, lineas, masLarga);
    }

    public static Nivel evaluar(long caracteres, int lineas, int lineaMasLarga) {
        if (caracteres >= MINIMO_CARACTERES || lineaMasLarga >= MINIMO_LINEA_LARGA) {
            return Nivel.MINIMO;
        }
        if (caracteres >= LIVIANO_CARACTERES || lineas >= LIVIANO_LINEAS || lineaMasLarga >= LIVIANO_LINEA_LARGA) {
            return Nivel.LIVIANO;
        }
        return Nivel.NORMAL;
    }
}
