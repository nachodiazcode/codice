package codice;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Locale;
import java.util.List;
import javax.swing.KeyStroke;

/** Atajos de menú. En macOS la tecla es Comando; en Windows y Linux, Control. */
public final class Atajos {
    public static final int MENU = mac() ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;

    private Atajos() {
    }

    public static boolean mac() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    public static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public static KeyStroke tecla(int codigo, boolean mayuscula) {
        int mascara = MENU;
        if (mayuscula) {
            mascara |= InputEvent.SHIFT_DOWN_MASK;
        }
        return KeyStroke.getKeyStroke(codigo, mascara);
    }

    public static KeyStroke rehacer() {
        return windows() ? tecla(KeyEvent.VK_Y, false) : tecla(KeyEvent.VK_Z, true);
    }

    public static List<KeyStroke> alternativasRehacer() {
        if (mac()) {
            return List.of();
        }
        return List.of(windows() ? tecla(KeyEvent.VK_Z, true) : tecla(KeyEvent.VK_Y, false));
    }

    public static String texto(int codigo, boolean mayuscula) {
        String simbolo = simbolo(codigo);
        if (mac()) {
            return (mayuscula ? "⌘⇧" : "⌘") + simbolo;
        }
        return "Ctrl+" + (mayuscula ? "Mayús+" : "") + simbolo;
    }

    /** Texto de un atajo cualquiera: ⌘⇧K en macOS, Ctrl+Mayús+K en el resto. */
    public static String texto(KeyStroke tecla) {
        if (tecla == null) {
            return "";
        }
        int m = tecla.getModifiers();
        String simbolo = simbolo(tecla.getKeyCode());
        if (mac()) {
            return ((m & InputEvent.CTRL_DOWN_MASK) != 0 ? "⌃" : "")
                    + ((m & InputEvent.ALT_DOWN_MASK) != 0 ? "⌥" : "")
                    + ((m & InputEvent.SHIFT_DOWN_MASK) != 0 ? "⇧" : "")
                    + ((m & InputEvent.META_DOWN_MASK) != 0 ? "⌘" : "")
                    + simbolo;
        }
        return ((m & InputEvent.CTRL_DOWN_MASK) != 0 ? "Ctrl+" : "")
                + ((m & InputEvent.ALT_DOWN_MASK) != 0 ? "Alt+" : "")
                + ((m & InputEvent.SHIFT_DOWN_MASK) != 0 ? "Mayús+" : "")
                + simbolo;
    }

    private static String simbolo(int codigo) {
        return switch (codigo) {
            case KeyEvent.VK_UP -> "↑";
            case KeyEvent.VK_DOWN -> "↓";
            case KeyEvent.VK_OPEN_BRACKET -> "[";
            case KeyEvent.VK_CLOSE_BRACKET -> "]";
            case KeyEvent.VK_BACK_SLASH -> "\\";
            case KeyEvent.VK_SPACE -> "Espacio";
            case KeyEvent.VK_ENTER -> "↵";
            case KeyEvent.VK_TAB -> "Tab";
            case KeyEvent.VK_EQUALS -> "+";
            case KeyEvent.VK_MINUS -> "−";
            case KeyEvent.VK_0 -> "0";
            case KeyEvent.VK_SLASH -> "/";
            default -> KeyEvent.getKeyText(codigo);
        };
    }
}
