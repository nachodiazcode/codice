package codice.editor;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Lee y escribe texto conservando el fin de línea y la codificación. */
public final class TextoArchivo {
    public final String texto;
    public final String finLinea;
    public final String codificacion;
    public final boolean binario;

    private TextoArchivo(String texto, String finLinea, String codificacion, boolean binario) {
        this.texto = texto;
        this.finLinea = finLinea;
        this.codificacion = codificacion;
        this.binario = binario;
    }

    public static TextoArchivo leer(byte[] datos) {
        if (datos == null) {
            return new TextoArchivo("", "\n", "UTF-8", false);
        }
        int inicio = 0;
        if (datos.length >= 3 && (datos[0] & 0xFF) == 0xEF && (datos[1] & 0xFF) == 0xBB
                && (datos[2] & 0xFF) == 0xBF) {
            inicio = 3;
        }
        if (tieneNulos(datos, inicio)) {
            return new TextoArchivo("", "\n", "UTF-8", true);
        }
        int largo = datos.length - inicio;
        String codificacion = "UTF-8";
        String texto;
        try {
            CharsetDecoder decodificador = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            texto = decodificador.decode(ByteBuffer.wrap(datos, inicio, largo)).toString();
        } catch (CharacterCodingException e) {
            codificacion = "ISO-8859-1";
            texto = new String(datos, inicio, largo, StandardCharsets.ISO_8859_1);
        }
        String fin = detectarFin(texto);
        return new TextoArchivo(normalizar(texto), fin, codificacion, false);
    }

    public static byte[] escribir(String texto, String finLinea, String codificacion) {
        String interno = normalizar(texto == null ? "" : texto);
        String salida = switch (finLinea == null ? "\n" : finLinea) {
            case "\r\n" -> interno.replace("\n", "\r\n");
            case "\r" -> interno.replace("\n", "\r");
            default -> interno;
        };
        if ("ISO-8859-1".equals(codificacion)) {
            return salida.getBytes(StandardCharsets.ISO_8859_1);
        }
        return salida.getBytes(StandardCharsets.UTF_8);
    }

    public static String detectarFin(String texto) {
        if (texto == null || texto.isEmpty() || texto.indexOf('\r') < 0) {
            return "\n";
        }
        int crlf = 0;
        int lf = 0;
        int cr = 0;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '\r') {
                if (i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    crlf++;
                    i++;
                } else {
                    cr++;
                }
            } else if (c == '\n') {
                lf++;
            }
        }
        if (crlf >= lf && crlf >= cr && crlf > 0) {
            return "\r\n";
        }
        if (cr > lf && cr > 0) {
            return "\r";
        }
        return "\n";
    }

    public static String normalizar(String texto) {
        if (texto.indexOf('\r') < 0) {
            return texto;
        }
        return texto.replace("\r\n", "\n").replace('\r', '\n');
    }

    public static String nombreFin(String finLinea) {
        return switch (finLinea) {
            case "\r\n" -> "CRLF";
            case "\r" -> "CR";
            default -> "LF";
        };
    }

    private static boolean tieneNulos(byte[] datos, int inicio) {
        int fin = Math.min(datos.length, inicio + 8000);
        for (int i = inicio; i < fin; i++) {
            if (datos[i] == 0) {
                return true;
            }
        }
        return false;
    }
}
