package codice;

import codice.tema.Paleta;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.font.TextAttribute;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.Border;

/** Colores del escritorio. Cambian cuando se elige otra paleta. */
public final class TemaInterfaz {
    public static Color FONDO = Paleta.GRUVBOX.fondo();
    public static Color EDITOR = Paleta.GRUVBOX.editor();
    public static Color ELEVADO = Paleta.GRUVBOX.elevado();
    public static Color TEXTO = Paleta.GRUVBOX.texto();
    public static Color TENUE = Paleta.GRUVBOX.tenue();
    public static Color ACENTO = Paleta.GRUVBOX.acento();
    public static Color SELECCION = Paleta.GRUVBOX.seleccion();
    public static Color LINEA = Paleta.GRUVBOX.linea();
    public static Color MARCA = Paleta.GRUVBOX.marca();
    /** Colores con significado: error o vencido, cuidado o pendiente, bien o hecho. Siguen al tema. */
    public static Color PELIGRO = new Color(0xE3896C);
    public static Color AVISO = new Color(0xE0B07A);
    public static Color EXITO = new Color(0x8FBF8A);

    private static final List<Runnable> oyentes = new ArrayList<>();

    private TemaInterfaz() {
    }

    public static void alCambiar(Runnable oyente) {
        oyentes.add(oyente);
    }

    public static void instalar() {
        aplicar(Paleta.actual());
    }

    public static void aplicar(Paleta paleta) {
        Paleta elegida = paleta == null ? Paleta.GRUVBOX : paleta;
        Paleta.usar(elegida);
        FONDO = elegida.fondo();
        EDITOR = elegida.editor();
        ELEVADO = elegida.elevado();
        TEXTO = elegida.texto();
        TENUE = elegida.tenue();
        ACENTO = elegida.acento();
        SELECCION = elegida.seleccion();
        LINEA = elegida.linea();
        MARCA = elegida.marca();
        // En temas claros, los mismos tonos más oscuros para que se lean sobre blanco.
        PELIGRO = new Color(elegida.claro() ? 0xB4472E : 0xE3896C);
        AVISO = new Color(elegida.claro() ? 0x93611A : 0xE0B07A);
        EXITO = new Color(elegida.claro() ? 0x3D7A38 : 0x8FBF8A);
        if (elegida.claro()) {
            FlatLightLaf.setup();
        } else {
            FlatDarkLaf.setup();
        }
        pintar();
        for (Runnable oyente : List.copyOf(oyentes)) {
            oyente.run();
        }
    }

    private static void pintar() {
        UIManager.put("defaultFont", UIManager.getFont("defaultFont"));
        UIManager.put("@background", FONDO);
        UIManager.put("Panel.background", FONDO);
        UIManager.put("MenuBar.background", FONDO);
        UIManager.put("MenuBar.foreground", TEXTO);
        UIManager.put("Menu.background", FONDO);
        UIManager.put("Menu.foreground", TEXTO);
        UIManager.put("MenuItem.background", FONDO);
        UIManager.put("MenuItem.foreground", TEXTO);
        UIManager.put("MenuItem.acceleratorForeground", TENUE);
        UIManager.put("PopupMenu.background", ELEVADO);
        UIManager.put("CheckBoxMenuItem.background", ELEVADO);
        UIManager.put("RadioButtonMenuItem.background", ELEVADO);
        UIManager.put("Separator.foreground", LINEA);
        UIManager.put("Component.borderColor", LINEA);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.arc", 6);
        UIManager.put("Button.arc", 6);
        UIManager.put("TextComponent.arc", 6);
        UIManager.put("Button.background", ELEVADO);
        UIManager.put("Button.foreground", TEXTO);
        UIManager.put("ToggleButton.background", ELEVADO);
        UIManager.put("ToggleButton.foreground", TEXTO);
        UIManager.put("TextField.background", ELEVADO);
        UIManager.put("TextField.foreground", TEXTO);
        UIManager.put("TextField.caretForeground", TEXTO);
        UIManager.put("TextArea.background", EDITOR);
        UIManager.put("TextArea.foreground", TEXTO);
        UIManager.put("TextArea.caretForeground", TEXTO);
        UIManager.put("List.background", FONDO);
        UIManager.put("List.foreground", TEXTO);
        UIManager.put("List.selectionBackground", MARCA);
        UIManager.put("List.selectionForeground", TEXTO);
        UIManager.put("Tree.background", FONDO);
        UIManager.put("Tree.textBackground", FONDO);
        UIManager.put("Tree.foreground", TEXTO);
        UIManager.put("Tree.textForeground", TEXTO);
        UIManager.put("Tree.selectionBackground", SELECCION);
        UIManager.put("Tree.selectionForeground", TEXTO);
        UIManager.put("Tree.selectionInactiveBackground", SELECCION);
        UIManager.put("Tree.selectionInactiveForeground", TEXTO);
        UIManager.put("Tree.paintLines", false);
        UIManager.put("Tree.rowHeight", 22);
        UIManager.put("Tree.leftChildIndent", 10);
        UIManager.put("Tree.rightChildIndent", 12);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.track", FONDO);
        UIManager.put("ScrollBar.thumb", Paleta.actual().claro() ? new Color(0xB7A894) : new Color(0x665C54));
        UIManager.put("ScrollPane.background", FONDO);
        UIManager.put("TabbedPane.tabType", "underlined");
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("TabbedPane.tabSeparatorsFullHeight", true);
        UIManager.put("TabbedPane.background", FONDO);
        UIManager.put("TabbedPane.foreground", TENUE);
        UIManager.put("TabbedPane.selectedBackground", EDITOR);
        UIManager.put("TabbedPane.selectedForeground", TEXTO);
        UIManager.put("TabbedPane.hoverColor", ELEVADO);
        UIManager.put("TabbedPane.underlineColor", ACENTO);
        UIManager.put("TabbedPane.inactiveUnderlineColor", ACENTO);
        // Con foco, la pestaña se rellena con este color: debe ser suave para que el texto se lea.
        UIManager.put("TabbedPane.focusColor", ELEVADO);
        UIManager.put("TabbedPane.contentAreaColor", EDITOR);
        UIManager.put("TabbedPane.tabHeight", 32);
        UIManager.put("TabbedPane.tabInsets", new Insets(0, 12, 0, 8));
        UIManager.put("TabbedPane.closeIconColor", TENUE);
        UIManager.put("TabbedPane.closeHoverForeground", TEXTO);
        UIManager.put("Label.foreground", TEXTO);
        UIManager.put("OptionPane.background", FONDO);
        UIManager.put("OptionPane.messageForeground", TEXTO);
        UIManager.put("ToolTip.background", ELEVADO);
        UIManager.put("ToolTip.foreground", TEXTO);
    }

    public static Border lineaSuperior() {
        return BorderFactory.createMatteBorder(1, 0, 0, 0, LINEA);
    }

    public static Border lineaInferior() {
        return BorderFactory.createMatteBorder(0, 0, 1, 0, LINEA);
    }

    /** «mono» (Códice Mono) o «script» (Códice Script): la letra del editor. */
    private static String tipografia = "mono";
    private static final Map<String, Font> FUENTES = new java.util.HashMap<>();

    public static String tipografia() {
        return tipografia;
    }

    public static void tipografia(String nueva) {
        tipografia = "script".equals(nueva) ? "script" : "mono";
    }

    /** Letra del código del editor: Códice Mono o Códice Script, con los símbolos unidos (=>, !==, ->). */
    public static Font fuenteEditor(int puntos) {
        return familia("script".equals(tipografia) ? "CodiceScript-Regular.ttf" : "CodiceMono-Regular.ttf", puntos);
    }

    /** La letra manuscrita para palabras clave, atributos y comentarios. */
    public static Font fuenteCursiva(int puntos) {
        Font f = familia("script".equals(tipografia) ? "CodiceScript-Italic.ttf" : "CodiceMono-Italic.ttf", puntos);
        return f;
    }

    /** La letra de una tipografía concreta («mono» o «script»), sin importar cuál esté en uso. */
    public static Font fuenteDe(String cual, int puntos) {
        return familia("script".equals(cual) ? "CodiceScript-Regular.ttf" : "CodiceMono-Regular.ttf", puntos);
    }

    /** Siempre Códice Mono: consola, Git y paletas, donde importa leer rápido y alineado. */
    public static Font fuenteMono(int puntos) {
        return familia("CodiceMono-Regular.ttf", puntos);
    }

    /** La negrita de Códice Mono: titulares y el logotipo. */
    public static Font fuenteMarca(int puntos) {
        return familia("CodiceMono-Bold.ttf", puntos);
    }

    private static Font familia(String archivo, int puntos) {
        Font base = FUENTES.get(archivo);
        if (base == null) {
            base = cargar(archivo);
            if (base == null) {
                base = elegirMono();
                if (archivo.contains("Bold")) {
                    base = base.deriveFont(Font.BOLD);
                } else if (archivo.contains("Italic")) {
                    base = base.deriveFont(Font.ITALIC);
                }
            }
            FUENTES.put(archivo, base);
        }
        return base.deriveFont((float) puntos);
    }

    private static Font cargar(String archivo) {
        try (InputStream entrada = TemaInterfaz.class.getResourceAsStream("/codice/fuentes/" + archivo)) {
            if (entrada == null) {
                return null;
            }
            Font fuente = Font.createFont(Font.TRUETYPE_FONT, entrada);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(fuente);
            return fuente.deriveFont(Map.of(TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON));
        } catch (IOException | java.awt.FontFormatException e) {
            return null;
        }
    }

    private static Font elegirMono() {
        String[] candidatas = {
            "JetBrains Mono", "SF Mono", "Menlo", "Consolas",
            "Cascadia Mono", "Cascadia Code", "DejaVu Sans Mono"
        };
        Set<String> disponibles = Set.of(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String nombre : candidatas) {
            if (disponibles.contains(nombre)) {
                return new Font(nombre, Font.PLAIN, 14);
            }
        }
        return new Font(Font.MONOSPACED, Font.PLAIN, 14);
    }
}
