package codice.tema;

import java.awt.Color;
import java.util.List;

/**
 * Paletas del editor. Drácula usa la paleta abierta de ese nombre.
 * Clásico recuerda el contraste de un editor oscuro de los años diez, con colores propios.
 */
public record Paleta(
        String id,
        String nombre,
        boolean claro,
        Color fondo,
        Color editor,
        Color elevado,
        Color texto,
        Color tenue,
        Color acento,
        Color seleccion,
        Color linea,
        Color marca,
        Color caret,
        Color comentario,
        Color clave,
        Color clave2,
        Color cadena,
        Color numero,
        Color funcion,
        Color tipo,
        Color pozo) {

    public static final Paleta GRUVBOX = new Paleta(
            "gruvbox", "Gruvbox", false,
            c(0x1D2021), c(0x282828), c(0x3C3836), c(0xEBDBB2), c(0xA89984),
            c(0xFE8019), c(0x504945), c(0x3C3836), c(0x356669), c(0xEBDBB2),
            c(0x928374), c(0xFB5B48), c(0xFE8019), c(0xB8BB26), c(0xD3869B),
            c(0xFABD2F), c(0x8EC07C), c(0x1D2021));

    public static final Paleta OSCURO = new Paleta(
            "oscuro", "Oscuro", false,
            c(0x1B1A18), c(0x23211E), c(0x2C2A26), c(0xE7E3DA), c(0x8D877C),
            c(0xE0B07A), c(0x34322E), c(0x3A3834), c(0x3D4A55), c(0xF3EFE6),
            c(0x7E786E), c(0xE3896C), c(0xE0B07A), c(0xD6C48A), c(0xC9A6E0),
            c(0x8FC8C2), c(0xE0B07A), c(0x161513));

    public static final Paleta CLARO = new Paleta(
            "claro", "Claro", true,
            c(0xF4F1EA), c(0xFBFAF7), c(0xECE8E1), c(0x2C2926), c(0x7A736A),
            c(0x9A5B2E), c(0xE4DDD2), c(0xDDD6CC), c(0xD5E2EA), c(0x2C2926),
            c(0x8A8178), c(0x9C4030), c(0x9A5B2E), c(0x6A5A28), c(0x6B4C8A),
            c(0x2F6F6A), c(0x9A5B2E), c(0xE7E2D8));

    public static final Paleta VINTAGE = new Paleta(
            "vintage", "Vintage", true,
            c(0xE9DCC4), c(0xF3E6C8), c(0xE2D0AE), c(0x3A2A1A), c(0x8A6A45),
            c(0x8C3B2A), c(0xD8C49A), c(0xCBB892), c(0xE4C9C0), c(0x3A2A1A),
            c(0x9A7B55), c(0x8C3B2A), c(0x6B4A2A), c(0x5C6B32), c(0x6B4A78),
            c(0x2F5D57), c(0x8C3B2A), c(0xE4D3B0));

    public static final Paleta CLASICO = new Paleta(
            "clasico", "Clásico", false,
            c(0x1E1F1C), c(0x272822), c(0x3E3D32), c(0xF8F8F2), c(0x75715E),
            c(0xA6E22E), c(0x49483E), c(0x3E3D32), c(0x49483E), c(0xF8F8F0),
            c(0x75715E), c(0xFA518E), c(0xFD971F), c(0xE6DB74), c(0xAE81FF),
            c(0xA6E22E), c(0x66D9EF), c(0x1A1B17));

    public static final Paleta DRACULA = new Paleta(
            "dracula", "Drácula", false,
            c(0x21222C), c(0x282A36), c(0x44475A), c(0xF8F8F2), c(0x6272A4),
            c(0xBD93F9), c(0x44475A), c(0x44475A), c(0x44475A), c(0xF8F8F2),
            c(0x6272A4), c(0xFF79C6), c(0x8BE9FD), c(0xF1FA8C), c(0xBD93F9),
            c(0x50FA7B), c(0x8BE9FD), c(0x1E1F29));

    /**
     * El tema propio de Códice: un letrero de neón de kiosco, de noche. Fondo ciruela casi negro;
     * rosa chicle para las palabras clave, menta para el texto entre comillas, mandarina para los
     * números, celeste para las funciones, limón para los tipos y lila para lo secundario.
     */
    public static final Paleta LETRERO = new Paleta(
            "letrero", "Letrero (neón de Códice)", false,
            c(0x110C16), c(0x18111E), c(0x251B2E), c(0xF1E9F7), c(0x8E7FA0),
            c(0xFF6FAE), c(0x2F2140), c(0x2A1F35), c(0x3A2552), c(0x8BFFD0),
            c(0x8F7BA3), c(0xFF6FAE), c(0xC6A2FF), c(0x8BFFD0), c(0xFFA866),
            c(0x6FD3FF), c(0xEFFF8A), c(0x0D0911));

    /*
     * Tres temas de oficina retrofuturista de mediados de siglo: madera, fósforo ámbar,
     * mostaza, naranja de máquina de escribir y verde azulado de taller.
     */

    /** Un despacho de nogal de noche, con la pantalla brillando en ámbar. */
    public static final Paleta DESPACHO = new Paleta(
            "despacho", "Despacho (nogal y ámbar)", false,
            c(0x140D08), c(0x1C130C), c(0x2A1D12), c(0xF2D7A6), c(0x9C7E5A),
            c(0xFF8A2A), c(0x4A2E16), c(0x33241A), c(0x4A2E16), c(0xFFB547),
            c(0x8C7558), c(0xFF8A2A), c(0xE0B44C), c(0xA9C27A), c(0xFFC66D),
            c(0x7FC8B8), c(0xE36A4F), c(0x0E0905));

    /** Un taller de paredes verde azulado, escritorios mostaza y repuestos naranja. */
    public static final Paleta TALLER = new Paleta(
            "taller", "Taller (verde azulado y mostaza)", false,
            c(0x0F2422), c(0x14302D), c(0x1D3F3B), c(0xE8E2CC), c(0x86A39C),
            c(0xF2A93B), c(0x2A5651), c(0x22423E), c(0x2A5651), c(0xFF8C3A),
            c(0x7E9B93), c(0xFF8C3A), c(0xF2C14E), c(0xC9D99A), c(0xFFB07A),
            c(0x9ED8E0), c(0xE8C9A0), c(0x0B1C1A));

    /** Papel crema de expediente, tinta café y una terminal mostaza con teclas naranja. */
    public static final Paleta EXPEDIENTE = new Paleta(
            "expediente", "Expediente (papel y mostaza)", true,
            c(0xEFE3C8), c(0xF7EEDB), c(0xE8D9B8), c(0x3A2A1C), c(0x8A7558),
            c(0xD05C1E), c(0xF0D27A), c(0xDCCBA6), c(0xEBD08A), c(0xD05C1E),
            c(0x9A8461), c(0xB24918), c(0x84660F), c(0x56702A), c(0x9D5819),
            c(0x2F6E6A), c(0x7A4A2A), c(0xE6D8BA));

    /* Años 40 y 50: terminales de fósforo, consolas esmaltadas y cafeterías de cromo. */

    /** Una terminal de fósforo verde: todo es el mismo verde, más o menos encendido. */
    public static final Paleta FOSFORO = new Paleta(
            "fosforo", "Fósforo (terminal verde)", false,
            c(0x06120A), c(0x0A1A10), c(0x112818), c(0x7DFF9B), c(0x3E8E55),
            c(0x9DFFB4), c(0x1E4A2B), c(0x153220), c(0x1E4A2B), c(0xB8FFC8),
            c(0x3F8A55), c(0xC8FFD4), c(0x9DFFB4), c(0x5BE07A), c(0xD7FF9E),
            c(0xA8FFE0), c(0x8CFFB8), c(0x040C06));

    /** Una consola de 1957: esmalte gris cálido, pantalla oscura y lucecitas pastel. */
    public static final Paleta CONSOLA = new Paleta(
            "consola", "Consola 1957 (esmalte y luces)", false,
            c(0x2B2A28), c(0x1F2124), c(0x34363A), c(0xE9E4D8), c(0x9A958A),
            c(0xF29BB5), c(0x3C3F55), c(0x3A3936), c(0x45424F), c(0x8FE3B0),
            c(0x8A8679), c(0xF29BB5), c(0xB9A3F0), c(0x8FE3B0), c(0xF2D27A),
            c(0x8FC9E8), c(0xF5B98A), c(0x18191B));

    /** Una cafetería de 1955: menta, crema, rojo cereza y turquesa. */
    public static final Paleta CAFETERIA = new Paleta(
            "cafeteria", "Cafetería 1955 (menta y cereza)", true,
            c(0xCFE8DC), c(0xFBF7EE), c(0xE3F1EA), c(0x1F2A2E), c(0x6E8580),
            c(0xD2343E), c(0xBFE3D3), c(0xC6DDD2), c(0xF5C9CC), c(0xD2343E),
            c(0x7F938E), c(0xC22F3A), c(0x2A7A83), c(0x2F7A4E), c(0xB0532B),
            c(0x1F6F9A), c(0x9B3F75), c(0xC4E0D3));

    /**
     * Anime pastel y tierno: la ventana en rosa sakura, lila y crema; el código en las versiones
     * profundas de esos mismos colores, para que se lea bien sobre el fondo claro.
     */
    public static final Paleta MOCHI = new Paleta(
            "mochi", "Mochi (anime pastel)", true,
            c(0xF7E8F3), c(0xFFF9FC), c(0xFBE6F1), c(0x3E2A4F), c(0x8B70A0),
            c(0xD95691), c(0xF9D5E8), c(0xEED6EA), c(0xF4CDE3), c(0xD95691),
            c(0x9D86B4), c(0xBE4778), c(0x8C5AC3), c(0x2D7F66), c(0xA16339),
            c(0x3B76AA), c(0x6464D0), c(0xF2DDED));

    /**
     * Una pradera pintada a la acuarela: papel crema y verde salvia en la ventana; en el código,
     * el cielo de verano, el pasto, el bosque profundo, un paraguas rojo y la tierra.
     */
    public static final Paleta PRADERA = new Paleta(
            "pradera", "Pradera (acuarela)", true,
            c(0xE6E9D8), c(0xF8F3E3), c(0xEEEBD9), c(0x2D3B30), c(0x6E7A66),
            c(0x3F86B5), c(0xD3E6EE), c(0xD8D6BF), c(0xD6E7C9), c(0xD2463C),
            c(0x8C8A6E), c(0xC14037), c(0x36739C), c(0x467836), c(0x986123),
            c(0x2C777F), c(0x8A5A3A), c(0xDEE2CF));

    public static final List<Paleta> TODAS = List.of(
            LETRERO, MOCHI, PRADERA, DESPACHO, TALLER, EXPEDIENTE, FOSFORO, CONSOLA, CAFETERIA,
            GRUVBOX, OSCURO, CLARO, VINTAGE, CLASICO, DRACULA);

    private static Paleta actual = GRUVBOX;

    public static Paleta actual() {
        return actual;
    }

    public static void usar(Paleta paleta) {
        actual = paleta == null ? GRUVBOX : paleta;
    }

    public static Paleta porId(String id) {
        if (id == null) {
            return GRUVBOX;
        }
        for (Paleta paleta : TODAS) {
            if (paleta.id.equals(id)) {
                return paleta;
            }
        }
        return GRUVBOX;
    }

    /** Tema de RSyntaxTextArea. El orden de las etiquetas sigue el DTD del resaltador. */
    public String xml() {
        String error = hex(claro ? c(0xF4D0D0) : c(0x5C2424));
        int delta = claro ? -10 : 8;
        return """
                <?xml version="1.0" encoding="UTF-8" ?>
                <!DOCTYPE RSyntaxTheme SYSTEM "theme.dtd">
                <RSyntaxTheme version="1.0">
                    <background color="%s"/>
                    <caret color="%s"/>
                    <selection useFG="true" fg="%s" bg="%s" roundedEdges="false"/>
                    <currentLineHighlight color="%s" fade="false"/>
                    <marginLine fg="%s"/>
                    <markAllHighlight color="%s"/>
                    <markOccurrencesHighlight color="%s" border="false"/>
                    <matchedBracket fg="%s" bg="%s" highlightBoth="true" animate="true"/>
                    <hyperlinks fg="%s"/>
                    <secondaryLanguages>
                        <language index="1" bg="%s"/>
                        <language index="2" bg="%s"/>
                        <language index="3" bg="%s"/>
                    </secondaryLanguages>
                    <gutterBackground color="%s"/>
                    <gutterBorder color="%s"/>
                    <lineNumbers fg="%s" currentFG="%s"/>
                    <foldIndicator fg="%s" armedFg="%s" iconBg="%s" iconArmedBg="%s"/>
                    <iconRowHeader activeLineRange="%s" inheritsGutterBG="true"/>
                    <tokenStyles>
                        <style token="IDENTIFIER" fg="%s"/>
                        <style token="RESERVED_WORD" fg="%s" bold="false"/>
                        <style token="RESERVED_WORD_2" fg="%s" bold="false"/>
                        <style token="ANNOTATION" fg="%s"/>
                        <style token="COMMENT_DOCUMENTATION" fg="%s" italic="true"/>
                        <style token="COMMENT_EOL" fg="%s" italic="true"/>
                        <style token="COMMENT_MULTILINE" fg="%s" italic="true"/>
                        <style token="COMMENT_KEYWORD" fg="%s"/>
                        <style token="COMMENT_MARKUP" fg="%s"/>
                        <style token="FUNCTION" fg="%s"/>
                        <style token="DATA_TYPE" fg="%s"/>
                        <style token="LITERAL_BOOLEAN" fg="%s"/>
                        <style token="LITERAL_NUMBER_DECIMAL_INT" fg="%s"/>
                        <style token="LITERAL_NUMBER_FLOAT" fg="%s"/>
                        <style token="LITERAL_NUMBER_HEXADECIMAL" fg="%s"/>
                        <style token="LITERAL_STRING_DOUBLE_QUOTE" fg="%s"/>
                        <style token="LITERAL_CHAR" fg="%s"/>
                        <style token="LITERAL_BACKQUOTE" fg="%s"/>
                        <style token="MARKUP_TAG_DELIMITER" fg="%s"/>
                        <style token="MARKUP_TAG_NAME" fg="%s"/>
                        <style token="MARKUP_TAG_ATTRIBUTE" fg="%s"/>
                        <style token="MARKUP_TAG_ATTRIBUTE_VALUE" fg="%s"/>
                        <style token="MARKUP_COMMENT" fg="%s"/>
                        <style token="MARKUP_DTD" fg="%s"/>
                        <style token="MARKUP_PROCESSING_INSTRUCTION" fg="%s"/>
                        <style token="MARKUP_CDATA" fg="%s"/>
                        <style token="MARKUP_CDATA_DELIMITER" fg="%s"/>
                        <style token="MARKUP_ENTITY_REFERENCE" fg="%s"/>
                        <style token="OPERATOR" fg="%s"/>
                        <style token="PREPROCESSOR" fg="%s"/>
                        <style token="REGEX" fg="%s"/>
                        <style token="SEPARATOR" fg="%s"/>
                        <style token="VARIABLE" fg="%s"/>
                        <style token="WHITESPACE" fg="%s"/>
                        <style token="ERROR_IDENTIFIER" fg="%s" bg="%s"/>
                        <style token="ERROR_NUMBER_FORMAT" fg="%s" bg="%s"/>
                        <style token="ERROR_STRING_DOUBLE" fg="%s" bg="%s"/>
                        <style token="ERROR_CHAR" fg="%s" bg="%s"/>
                    </tokenStyles>
                </RSyntaxTheme>
                """.formatted(
                hex(editor), hex(caret), hex(texto), hex(marca),
                hex(elevado), hex(linea), hex(mezclar(acento, claro ? 40 : -30)), hex(linea),
                hex(acento), hex(seleccion), hex(funcion),
                hex(mezclar(editor, delta)), hex(mezclar(editor, delta / 2)), hex(mezclar(editor, -delta / 2)),
                hex(editor), hex(editor),
                hex(tenue), hex(texto),
                hex(tenue), hex(acento), hex(editor), hex(seleccion),
                hex(linea),
                hex(texto), hex(clave), hex(clave2), hex(clave2),
                hex(comentario), hex(comentario), hex(comentario), hex(acento), hex(comentario),
                hex(funcion), hex(tipo),
                hex(numero), hex(numero), hex(numero), hex(numero),
                hex(cadena), hex(cadena), hex(cadena),
                hex(tenue), hex(clave), hex(clave2), hex(cadena),
                hex(comentario), hex(numero), hex(numero),
                hex(texto), hex(acento), hex(numero),
                hex(clave), hex(numero), hex(numero),
                hex(texto), hex(clave2), hex(texto),
                hex(texto), error, hex(texto), error, hex(texto), error, hex(texto), error);
    }

    private static Color c(int rgb) {
        return new Color(rgb);
    }

    private static String hex(Color color) {
        return String.format("%02X%02X%02X", color.getRed(), color.getGreen(), color.getBlue());
    }

    private static Color mezclar(Color color, int delta) {
        return new Color(canal(color.getRed() + delta), canal(color.getGreen() + delta), canal(color.getBlue() + delta));
    }

    private static int canal(int valor) {
        return Math.max(0, Math.min(255, valor));
    }
}
