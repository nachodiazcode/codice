package codice.resumen;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Un borrador de correo como enlace mailto: (RFC 6068). Códice no envía nada ni guarda contraseñas:
 * el borrador se abre en el programa de correo y la persona decide si lo manda.
 */
public final class Correo {
    private Correo() {
    }

    /** Los programas de correo cortan los mailto: muy largos; más allá de esto el cuerpo se resume. */
    public static final int LIMITE_CUERPO = 1800;
    private static final String AVISO_CORTE = "\n\n[…el resumen completo quedó copiado: pégalo aquí con ⌘V]";

    /** ¿Parece una dirección de correo? Simple a propósito: el programa de correo hace el resto. */
    public static boolean valido(String direccion) {
        return direccion != null && direccion.strip().matches("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[^\\s@,;<>]{2,}");
    }

    /** ¿El cuerpo cabe entero en el enlace? */
    public static boolean cabe(String cuerpo) {
        return cuerpo.length() <= LIMITE_CUERPO;
    }

    public static URI borrador(String para, String asunto, String cuerpo) {
        String texto = cuerpo;
        if (!cabe(texto)) {
            int corte = texto.lastIndexOf('\n', LIMITE_CUERPO - AVISO_CORTE.length());
            texto = texto.substring(0, Math.max(0, corte)) + AVISO_CORTE;
        }
        String destino = valido(para) ? codificar(para.strip()).replace("%40", "@") : "";
        return URI.create("mailto:" + destino + "?subject=" + codificar(asunto) + "&body="
                + codificar(texto.replace("\r\n", "\n").replace("\n", "\r\n")));
    }

    static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
