package codice.ui;

import codice.Atajos;
import codice.TemaInterfaz;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.util.Map;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

/** Acciones cotidianas del editor, a mano sin quitarle el foco al código. */
final class BarraEdicion extends JPanel {
    private final JButton deshacer;
    private final JButton rehacer;
    private final JButton comandos;
    private final JButton atajos;
    private final JToggleButton enfoque;
    private final JLabel estado = new JLabel();
    private boolean sinGuardar;

    BarraEdicion(Runnable deshacer, Runnable rehacer, Runnable comandos,
            Runnable atajos, Runnable enfoque) {
        super(new BorderLayout(12, 0));
        this.deshacer = boton("↶ Deshacer", deshacer);
        this.rehacer = boton("↷ Rehacer", rehacer);
        this.comandos = boton("Comandos", comandos);
        this.atajos = boton("Atajos", atajos);
        this.enfoque = new JToggleButton("Enfoque");
        preparar(this.enfoque);
        this.enfoque.addActionListener(e -> enfoque.run());

        JPanel izquierda = fila();
        izquierda.add(this.deshacer);
        izquierda.add(this.rehacer);
        estado.setFont(estado.getFont().deriveFont(Font.PLAIN, 11f));
        estado.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        izquierda.add(estado);

        JPanel derecha = fila();
        derecha.add(this.comandos);
        derecha.add(this.atajos);
        derecha.add(this.enfoque);
        add(izquierda, BorderLayout.WEST);
        add(derecha, BorderLayout.EAST);
        setPreferredSize(new Dimension(0, 38));
        setMinimumSize(new Dimension(0, 38));
        atajos(Map.of());
        mostrar(null);
        repintar();
    }

    void mostrar(Documento documento) {
        deshacer.setEnabled(documento != null && documento.area.canUndo());
        rehacer.setEnabled(documento != null && documento.area.canRedo());
        sinGuardar = documento != null && (documento.sucio || documento.ruta == null);
        estado.setText(documento == null ? "Listo para crear" : sinGuardar ? "● Sin guardar" : "Guardado");
        estado.setToolTipText(documento == null ? "Abre un archivo o crea un documento"
                : sinGuardar ? "Hay cambios pendientes de guardar" : "Todos los cambios están guardados");
        estado.setForeground(sinGuardar ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
    }

    void atajos(Map<String, KeyStroke> teclas) {
        Map<String, KeyStroke> actuales = teclas == null ? Map.of() : teclas;
        explicar(deshacer, "Deshacer", actuales.get("edicion.deshacer"));
        explicar(rehacer, "Rehacer", actuales.get("edicion.rehacer"));
        explicar(comandos, "Buscar y ejecutar un comando", actuales.get("ayuda.comandos"));
        explicar(atajos, "Ver y personalizar los atajos", actuales.get("ayuda.atajos"));
        explicar(enfoque, "Alternar el modo enfoque", actuales.get("vista.enfoque"));
    }

    void enfoque(boolean activo) {
        enfoque.setSelected(activo);
        enfoque.setForeground(activo ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
        enfoque.getAccessibleContext().setAccessibleDescription(
                activo ? "Modo enfoque activado" : "Modo enfoque desactivado");
    }

    void repintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createCompoundBorder(
                TemaInterfaz.lineaInferior(),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        for (AbstractButton boton : new AbstractButton[]{deshacer, rehacer, comandos, atajos, enfoque}) {
            boton.setBackground(TemaInterfaz.FONDO);
            boton.setForeground(TemaInterfaz.TENUE);
            boton.putClientProperty("FlatLaf.style", Map.of(
                    "hoverBackground", TemaInterfaz.ELEVADO,
                    "pressedBackground", TemaInterfaz.SELECCION));
        }
        enfoque.putClientProperty("FlatLaf.style", Map.of(
                "hoverBackground", TemaInterfaz.ELEVADO,
                "pressedBackground", TemaInterfaz.SELECCION,
                "selectedBackground", TemaInterfaz.SELECCION,
                "selectedForeground", TemaInterfaz.ACENTO));
        estado.setForeground(sinGuardar ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
        enfoque(enfoque.isSelected());
        repaint();
    }

    private static JPanel fila() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        fila.setOpaque(false);
        return fila;
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        preparar(boton);
        boton.addActionListener(e -> accion.run());
        return boton;
    }

    private static void preparar(AbstractButton boton) {
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setFocusable(false);
        boton.setFocusPainted(false);
        boton.setMargin(new Insets(3, 7, 3, 7));
        boton.setFont(boton.getFont().deriveFont(Font.PLAIN, 12f));
    }

    private static void explicar(AbstractButton boton, String texto, KeyStroke tecla) {
        String atajo = Atajos.texto(tecla);
        String ayuda = atajo.isEmpty() ? texto : texto + " · " + atajo;
        boton.setToolTipText(ayuda);
        boton.getAccessibleContext().setAccessibleDescription(ayuda);
    }
}
