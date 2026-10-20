package codice.ui;

import codice.TemaInterfaz;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Una franja cuando la carpeta parece un framework conocido. */
final class Aviso extends JPanel {
    private final JLabel texto = new JLabel(" ");
    private Runnable alUsar = () -> {
    };
    private Runnable alCerrar = () -> {
    };

    Aviso() {
        super(new BorderLayout(8, 0));
        setBackground(TemaInterfaz.ELEVADO);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, TemaInterfaz.ACENTO),
                BorderFactory.createEmptyBorder(6, 10, 6, 8)));
        texto.setForeground(TemaInterfaz.TEXTO);
        JButton usar = new JButton("Usar");
        JButton no = new JButton("Ahora no");
        usar.putClientProperty("JButton.buttonType", "borderless");
        no.putClientProperty("JButton.buttonType", "borderless");
        usar.addActionListener(e -> alUsar.run());
        no.addActionListener(e -> alCerrar.run());
        JPanel acciones = new JPanel();
        acciones.setOpaque(false);
        acciones.add(usar);
        acciones.add(no);
        add(texto, BorderLayout.CENTER);
        add(acciones, BorderLayout.EAST);
        setVisible(false);
    }

    void mostrar(String mensaje, Runnable usar, Runnable cerrar) {
        texto.setText(mensaje);
        alUsar = usar == null ? () -> {
        } : usar;
        alCerrar = cerrar == null ? () -> {
        } : cerrar;
        setVisible(true);
    }

    void ocultar() {
        setVisible(false);
    }

    void repintar() {
        setBackground(TemaInterfaz.ELEVADO);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, TemaInterfaz.ACENTO),
                BorderFactory.createEmptyBorder(6, 10, 6, 8)));
        texto.setForeground(TemaInterfaz.TEXTO);
    }
}
