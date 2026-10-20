package codice.ia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** JSON justo para hablar con el motor local: objetos, listas, textos, números y verdad. */
public final class Json {
    private final String fuente;
    private int i;

    private Json(String fuente) {
        this.fuente = fuente;
    }

    public static Object leer(String texto) {
        if (texto == null) {
            throw new IllegalArgumentException("JSON vacío.");
        }
        Json lector = new Json(texto);
        Object valor = lector.valor();
        lector.espacios();
        if (lector.i != texto.length()) {
            throw new IllegalArgumentException("Sobra texto en el JSON.");
        }
        return valor;
    }

    public static String escribir(Object valor) {
        StringBuilder salida = new StringBuilder();
        escribir(valor, salida);
        return salida.toString();
    }

    private static void escribir(Object valor, StringBuilder salida) {
        if (valor == null) {
            salida.append("null");
        } else if (valor instanceof String texto) {
            texto(texto, salida);
        } else if (valor instanceof Number || valor instanceof Boolean) {
            salida.append(valor);
        } else if (valor instanceof Map<?, ?> mapa) {
            salida.append('{');
            boolean primero = true;
            for (Map.Entry<?, ?> e : mapa.entrySet()) {
                if (!primero) {
                    salida.append(',');
                }
                primero = false;
                texto(String.valueOf(e.getKey()), salida);
                salida.append(':');
                escribir(e.getValue(), salida);
            }
            salida.append('}');
        } else if (valor instanceof List<?> lista) {
            salida.append('[');
            for (int k = 0; k < lista.size(); k++) {
                if (k > 0) {
                    salida.append(',');
                }
                escribir(lista.get(k), salida);
            }
            salida.append(']');
        } else {
            texto(valor.toString(), salida);
        }
    }

    private static void texto(String texto, StringBuilder salida) {
        salida.append('"');
        for (int k = 0; k < texto.length(); k++) {
            char c = texto.charAt(k);
            switch (c) {
                case '"' -> salida.append("\\\"");
                case '\\' -> salida.append("\\\\");
                case '\n' -> salida.append("\\n");
                case '\r' -> salida.append("\\r");
                case '\t' -> salida.append("\\t");
                default -> {
                    if (c < 0x20 || c == ' ' || c == ' ') {
                        salida.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        salida.append(c);
                    }
                }
            }
        }
        salida.append('"');
    }

    private Object valor() {
        espacios();
        if (i >= fuente.length()) {
            throw new IllegalArgumentException("JSON cortado.");
        }
        char c = fuente.charAt(i);
        return switch (c) {
            case '{' -> objeto();
            case '[' -> lista();
            case '"' -> cadena();
            case 't' -> palabra("true", Boolean.TRUE);
            case 'f' -> palabra("false", Boolean.FALSE);
            case 'n' -> palabra("null", null);
            default -> numero();
        };
    }

    private Map<String, Object> objeto() {
        Map<String, Object> mapa = new LinkedHashMap<>();
        i++;
        espacios();
        if (mira('}')) {
            return mapa;
        }
        while (true) {
            espacios();
            String clave = cadena();
            espacios();
            esperar(':');
            mapa.put(clave, valor());
            espacios();
            if (mira('}')) {
                return mapa;
            }
            esperar(',');
        }
    }

    private List<Object> lista() {
        List<Object> lista = new ArrayList<>();
        i++;
        espacios();
        if (mira(']')) {
            return lista;
        }
        while (true) {
            lista.add(valor());
            espacios();
            if (mira(']')) {
                return lista;
            }
            esperar(',');
        }
    }

    private String cadena() {
        esperar('"');
        StringBuilder salida = new StringBuilder();
        while (i < fuente.length()) {
            char c = fuente.charAt(i++);
            if (c == '"') {
                return salida.toString();
            }
            if (c != '\\') {
                salida.append(c);
                continue;
            }
            if (i >= fuente.length()) {
                break;
            }
            char n = fuente.charAt(i++);
            switch (n) {
                case 'n' -> salida.append('\n');
                case 'r' -> salida.append('\r');
                case 't' -> salida.append('\t');
                case 'b' -> salida.append('\b');
                case 'f' -> salida.append('\f');
                case 'u' -> {
                    if (i + 4 > fuente.length()) {
                        throw new IllegalArgumentException("Escape \\u cortado.");
                    }
                    salida.append((char) Integer.parseInt(fuente.substring(i, i + 4), 16));
                    i += 4;
                }
                default -> salida.append(n);
            }
        }
        throw new IllegalArgumentException("Texto sin cerrar.");
    }

    private Double numero() {
        int inicio = i;
        while (i < fuente.length() && "+-0123456789.eE".indexOf(fuente.charAt(i)) >= 0) {
            i++;
        }
        if (inicio == i) {
            throw new IllegalArgumentException("Esperaba un valor en " + inicio + ".");
        }
        return Double.parseDouble(fuente.substring(inicio, i));
    }

    private Object palabra(String palabra, Object valor) {
        if (!fuente.startsWith(palabra, i)) {
            throw new IllegalArgumentException("Esperaba " + palabra + ".");
        }
        i += palabra.length();
        return valor;
    }

    private void espacios() {
        while (i < fuente.length() && Character.isWhitespace(fuente.charAt(i))) {
            i++;
        }
    }

    private boolean mira(char c) {
        if (i < fuente.length() && fuente.charAt(i) == c) {
            i++;
            return true;
        }
        return false;
    }

    private void esperar(char c) {
        if (!mira(c)) {
            throw new IllegalArgumentException("Esperaba '" + c + "' en " + i + ".");
        }
    }
}
