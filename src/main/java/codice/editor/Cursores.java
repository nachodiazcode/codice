package codice.editor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Lógica de varios cursores sobre un texto, sin interfaz. Cada selección tiene ancla y cabeza;
 * en una lista de selecciones la última es la principal (la que ve el editor).
 */
public final class Cursores {
    public record Sel(int ancla, int cabeza) {
        public static Sel cursor(int posicion) {
            return new Sel(posicion, posicion);
        }

        public int inicio() {
            return Math.min(ancla, cabeza);
        }

        public int fin() {
            return Math.max(ancla, cabeza);
        }

        public boolean vacia() {
            return ancla == cabeza;
        }
    }

    /** Cambio sobre el texto original: sustituir [inicio, fin) por texto. */
    public record Edicion(int inicio, int fin, String texto) {
    }

    /** Ediciones en orden ascendente (coordenadas del texto original) y las selecciones ya desplazadas. */
    public record Resultado(List<Edicion> ediciones, List<Sel> selecciones) {
    }

    public enum Direccion { IZQUIERDA, DERECHA, ARRIBA, ABAJO, INICIO, FIN }

    public static final int MAXIMO = 20000;

    private Cursores() {
    }

    /** Ordena, junta las que se pisan y descarta duplicados. */
    public static List<Sel> normalizar(List<Sel> selecciones) {
        List<Sel> orden = new ArrayList<>(selecciones);
        orden.sort(Comparator.comparingInt(Sel::inicio).thenComparingInt(Sel::fin));
        List<Sel> salida = new ArrayList<>();
        for (Sel actual : orden) {
            if (!salida.isEmpty()) {
                Sel previa = salida.get(salida.size() - 1);
                boolean pisa = actual.inicio() < previa.fin()
                        || (actual.inicio() == previa.inicio() && actual.fin() == previa.fin());
                if (pisa) {
                    boolean adelante = actual.cabeza() >= actual.ancla();
                    int inicio = Math.min(previa.inicio(), actual.inicio());
                    int fin = Math.max(previa.fin(), actual.fin());
                    salida.set(salida.size() - 1, adelante ? new Sel(inicio, fin) : new Sel(fin, inicio));
                    continue;
                }
            }
            salida.add(actual);
        }
        return salida;
    }

    /** Cambia cada selección por lo que devuelva {@code que}. Los cursores acaban tras lo insertado. */
    public static Resultado reemplazar(CharSequence texto, List<Sel> selecciones, Function<Sel, String> que) {
        List<Sel> sels = normalizar(selecciones);
        List<Edicion> ediciones = new ArrayList<>(sels.size());
        List<Sel> nuevas = new ArrayList<>(sels.size());
        int delta = 0;
        for (Sel s : sels) {
            String ins = que.apply(s);
            ediciones.add(new Edicion(s.inicio(), s.fin(), ins));
            int punto = s.inicio() + delta + ins.length();
            nuevas.add(Sel.cursor(punto));
            delta += ins.length() - (s.fin() - s.inicio());
        }
        return new Resultado(ediciones, nuevas);
    }

    /** Retroceso o suprimir: borra la selección o, si es solo un cursor, un carácter. */
    public static Resultado borrar(CharSequence texto, List<Sel> selecciones, boolean atras) {
        List<int[]> rangos = new ArrayList<>();
        for (Sel s : normalizar(selecciones)) {
            int a = s.inicio();
            int b = s.fin();
            if (s.vacia()) {
                if (atras && a > 0) {
                    a = anterior(texto, a);
                } else if (!atras && b < texto.length()) {
                    b = siguiente(texto, b);
                }
            }
            rangos.add(new int[] {a, b});
        }
        List<int[]> union = new ArrayList<>();
        for (int[] r : rangos) {
            if (!union.isEmpty() && r[0] < union.get(union.size() - 1)[1]) {
                int[] previo = union.get(union.size() - 1);
                previo[1] = Math.max(previo[1], r[1]);
            } else {
                union.add(new int[] {r[0], r[1]});
            }
        }
        List<Edicion> ediciones = new ArrayList<>();
        List<Sel> nuevas = new ArrayList<>();
        int delta = 0;
        for (int[] r : union) {
            ediciones.add(new Edicion(r[0], r[1], ""));
            nuevas.add(Sel.cursor(r[0] + delta));
            delta -= r[1] - r[0];
        }
        return new Resultado(ediciones, nuevas);
    }

    /** Mueve cada selección; con {@code extender} conserva el ancla (Mayús). */
    public static List<Sel> mover(CharSequence texto, List<Sel> selecciones, Direccion direccion, boolean extender) {
        List<Sel> salida = new ArrayList<>();
        for (Sel s : selecciones) {
            int cabeza = s.cabeza();
            if (!extender && !s.vacia() && (direccion == Direccion.IZQUIERDA || direccion == Direccion.DERECHA)) {
                int punto = direccion == Direccion.IZQUIERDA ? s.inicio() : s.fin();
                salida.add(Sel.cursor(punto));
                continue;
            }
            int destino = switch (direccion) {
                case IZQUIERDA -> cabeza > 0 ? anterior(texto, cabeza) : 0;
                case DERECHA -> cabeza < texto.length() ? siguiente(texto, cabeza) : texto.length();
                case INICIO -> inicioLinea(texto, cabeza);
                case FIN -> finLinea(texto, cabeza);
                case ARRIBA -> lineaVecina(texto, cabeza, -1);
                case ABAJO -> lineaVecina(texto, cabeza, 1);
            };
            salida.add(extender ? new Sel(s.ancla(), destino) : Sel.cursor(destino));
        }
        return normalizar(salida);
    }

    /**
     * ⌘D: con un cursor vacío elige la palabra; si no, suma la siguiente coincidencia
     * (buscando después de la última selección y dando la vuelta). Devuelve la misma lista si no hay más.
     */
    public static List<Sel> sumarSiguiente(CharSequence texto, List<Sel> selecciones) {
        if (selecciones.isEmpty() || selecciones.size() >= MAXIMO) {
            return selecciones;
        }
        Sel principal = selecciones.get(selecciones.size() - 1);
        if (principal.vacia()) {
            Sel palabra = palabraEn(texto, principal.cabeza());
            if (palabra == null) {
                return selecciones;
            }
            List<Sel> nuevas = new ArrayList<>(selecciones.subList(0, selecciones.size() - 1));
            nuevas.add(palabra);
            return nuevas;
        }
        String buscado = texto.subSequence(principal.inicio(), principal.fin()).toString();
        int desde = 0;
        for (Sel s : selecciones) {
            desde = Math.max(desde, s.fin());
        }
        int hallado = primeraLibre(texto, selecciones, buscado, desde);
        if (hallado < 0) {
            return selecciones;
        }
        List<Sel> nuevas = new ArrayList<>(selecciones);
        nuevas.add(new Sel(hallado, hallado + buscado.length()));
        return nuevas;
    }

    /** ⌘⇧L: una selección por cada coincidencia de la selección principal (o de su palabra). */
    public static List<Sel> todasIguales(CharSequence texto, List<Sel> selecciones) {
        if (selecciones.isEmpty()) {
            return selecciones;
        }
        Sel principal = selecciones.get(selecciones.size() - 1);
        if (principal.vacia()) {
            Sel palabra = palabraEn(texto, principal.cabeza());
            if (palabra == null) {
                return selecciones;
            }
            principal = palabra;
        }
        String buscado = texto.subSequence(principal.inicio(), principal.fin()).toString();
        List<Sel> salida = new ArrayList<>();
        int desde = 0;
        while (salida.size() < MAXIMO) {
            int hallado = indiceDe(texto, buscado, desde);
            if (hallado < 0) {
                break;
            }
            salida.add(new Sel(hallado, hallado + buscado.length()));
            desde = hallado + buscado.length();
        }
        return salida.isEmpty() ? selecciones : salida;
    }

    /** Suma un cursor en la línea de arriba o de abajo de la selección más extrema, en la misma columna. */
    public static List<Sel> sumarEnLinea(CharSequence texto, List<Sel> selecciones, boolean arriba) {
        if (selecciones.isEmpty() || selecciones.size() >= MAXIMO) {
            return selecciones;
        }
        Sel extremo = selecciones.get(0);
        for (Sel s : selecciones) {
            boolean mejor = arriba ? s.cabeza() < extremo.cabeza() : s.cabeza() > extremo.cabeza();
            if (mejor) {
                extremo = s;
            }
        }
        int columna = selecciones.get(0).cabeza() - inicioLinea(texto, selecciones.get(0).cabeza());
        int destino = lineaVecina(texto, extremo.cabeza(), arriba ? -1 : 1, columna);
        if (destino == extremo.cabeza()) {
            return selecciones;
        }
        List<Sel> nuevas = new ArrayList<>(selecciones);
        nuevas.add(Sel.cursor(destino));
        return nuevas;
    }

    /** ⌥⇧I: un cursor al final de cada línea tocada por la selección. */
    public static List<Sel> alFinalDeCadaLinea(CharSequence texto, List<Sel> selecciones) {
        List<Sel> salida = new ArrayList<>();
        for (Sel s : normalizar(selecciones)) {
            if (s.vacia()) {
                salida.add(s);
                continue;
            }
            int linea = inicioLinea(texto, s.inicio());
            while (linea <= s.fin() && salida.size() < MAXIMO) {
                int fin = Math.min(finLinea(texto, linea), s.fin());
                if (linea < s.fin() || linea == s.inicio()) {
                    salida.add(Sel.cursor(fin));
                }
                int siguiente = finLinea(texto, linea) + 1;
                if (siguiente <= linea) {
                    break;
                }
                linea = siguiente;
            }
        }
        return salida.isEmpty() ? selecciones : normalizar(salida);
    }

    /** Reparte lo copiado: una línea por cursor si coinciden, y si no el mismo texto en todos. */
    public static List<String> repartir(String pegado, int cursores) {
        String limpio = pegado == null ? "" : pegado.replace("\r\n", "\n").replace('\r', '\n');
        String sinFinal = limpio.endsWith("\n") ? limpio.substring(0, limpio.length() - 1) : limpio;
        List<String> lineas = List.of(sinFinal.split("\n", -1));
        List<String> salida = new ArrayList<>(cursores);
        for (int i = 0; i < cursores; i++) {
            salida.add(lineas.size() == cursores ? lineas.get(i) : limpio);
        }
        return salida;
    }

    /** Lo seleccionado en cada cursor, separado por saltos de línea. */
    public static String copiar(CharSequence texto, List<Sel> selecciones) {
        StringBuilder salida = new StringBuilder();
        for (Sel s : normalizar(selecciones)) {
            if (s.vacia()) {
                continue;
            }
            if (salida.length() > 0) {
                salida.append('\n');
            }
            salida.append(texto, s.inicio(), s.fin());
        }
        return salida.toString();
    }

    public static Sel palabraEn(CharSequence texto, int posicion) {
        int a = posicion;
        int b = posicion;
        while (a > 0 && esPalabra(texto.charAt(a - 1))) {
            a--;
        }
        while (b < texto.length() && esPalabra(texto.charAt(b))) {
            b++;
        }
        return a < b ? new Sel(a, b) : null;
    }

    public static boolean esPalabra(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }

    public static int inicioLinea(CharSequence texto, int posicion) {
        int i = Math.min(posicion, texto.length());
        while (i > 0 && texto.charAt(i - 1) != '\n') {
            i--;
        }
        return i;
    }

    public static int finLinea(CharSequence texto, int posicion) {
        int i = Math.max(0, posicion);
        while (i < texto.length() && texto.charAt(i) != '\n') {
            i++;
        }
        return i;
    }

    /** Espacios y tabuladores con los que empieza la línea de esa posición. */
    public static String sangria(CharSequence texto, int posicion) {
        int inicio = inicioLinea(texto, posicion);
        int fin = inicio;
        while (fin < texto.length() && (texto.charAt(fin) == ' ' || texto.charAt(fin) == '\t')) {
            fin++;
        }
        return texto.subSequence(inicio, Math.min(fin, Math.max(inicio, posicion))).toString();
    }

    private static int lineaVecina(CharSequence texto, int posicion, int sentido) {
        return lineaVecina(texto, posicion, sentido, posicion - inicioLinea(texto, posicion));
    }

    private static int lineaVecina(CharSequence texto, int posicion, int sentido, int columna) {
        int inicio = inicioLinea(texto, posicion);
        if (sentido < 0) {
            if (inicio == 0) {
                return posicion;
            }
            int inicioAnterior = inicioLinea(texto, inicio - 1);
            return inicioAnterior + Math.min(columna, inicio - 1 - inicioAnterior);
        }
        int fin = finLinea(texto, posicion);
        if (fin >= texto.length()) {
            return posicion;
        }
        int inicioSiguiente = fin + 1;
        int finSiguiente = finLinea(texto, inicioSiguiente);
        return inicioSiguiente + Math.min(columna, finSiguiente - inicioSiguiente);
    }

    private static int anterior(CharSequence texto, int posicion) {
        int p = posicion - 1;
        if (p > 0 && Character.isLowSurrogate(texto.charAt(p)) && Character.isHighSurrogate(texto.charAt(p - 1))) {
            p--;
        }
        return Math.max(0, p);
    }

    private static int siguiente(CharSequence texto, int posicion) {
        int p = posicion + 1;
        if (p < texto.length() && Character.isHighSurrogate(texto.charAt(posicion))
                && Character.isLowSurrogate(texto.charAt(p))) {
            p++;
        }
        return Math.min(texto.length(), p);
    }

    private static boolean ocupada(List<Sel> selecciones, int inicio, int fin) {
        for (Sel s : selecciones) {
            if (s.inicio() == inicio && s.fin() == fin) {
                return true;
            }
        }
        return false;
    }

    /** Primera coincidencia sin seleccionar desde {@code desde}, dando la vuelta al documento. */
    private static int primeraLibre(CharSequence texto, List<Sel> selecciones, String buscado, int desde) {
        int largo = buscado.length();
        int posicion = indiceDe(texto, buscado, desde);
        boolean vuelta = false;
        while (true) {
            if (posicion < 0) {
                if (vuelta) {
                    return -1;
                }
                vuelta = true;
                posicion = indiceDe(texto, buscado, 0);
                continue;
            }
            if (vuelta && posicion >= desde && desde > 0) {
                return -1;
            }
            if (!ocupada(selecciones, posicion, posicion + largo)) {
                return posicion;
            }
            posicion = indiceDe(texto, buscado, posicion + largo);
        }
    }

    /** indexOf sobre cualquier CharSequence, sin copiar el documento a un String. */
    public static int indiceDe(CharSequence texto, String buscado, int desde) {
        int largo = buscado.length();
        if (largo == 0) {
            return -1;
        }
        char primero = buscado.charAt(0);
        int ultimo = texto.length() - largo;
        for (int i = Math.max(0, desde); i <= ultimo; i++) {
            if (texto.charAt(i) != primero) {
                continue;
            }
            int j = 1;
            while (j < largo && texto.charAt(i + j) == buscado.charAt(j)) {
                j++;
            }
            if (j == largo) {
                return i;
            }
        }
        return -1;
    }
}
