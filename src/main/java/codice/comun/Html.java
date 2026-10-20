package codice.comun;

import java.awt.Color;

/** Lo mínimo para armar etiquetas HTML de Swing sin que un «<» del usuario rompa el texto. */
public final class Html {
    private Html() {
    }

    /** Escapa &, <, >, comillas y apóstrofo: sirve dentro del texto y dentro de atributos. */
    public static String escapar(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    /** Como {@link #escapar}, y además convierte los saltos de línea en {@code <br>}. */
    public static String conSaltos(String texto) {
        return escapar(texto).replace("\n", "<br>");
    }

    /** «ff6fae»: el color para {@code <font color='#…'>}. */
    public static String hex(Color color) {
        return String.format("%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }
}
