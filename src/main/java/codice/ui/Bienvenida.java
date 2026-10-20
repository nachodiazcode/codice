package codice.ui;

import codice.Atajos;
import codice.TemaInterfaz;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Pantalla quieta de un escritorio vacío, con los atajos a la vista. */
final class Bienvenida extends JPanel {
    interface Acciones {
        void carpeta();

        void archivo();

        void nuevo();

        void proyecto();

        void proyectoVacio();

        void paleta();

        void comandos();

        void buscar();

        void consola();

        void complementos();

        void oficio();

        void sala();

        /** Abre «Apoyar a Códice». */
        default void apoyo() {
        }
    }

    private final Marca titulo = new Marca(48);
    private final JLabel sub = new JLabel("<html><body style='width:420px'>Editor para macOS, Windows y Linux. "
            + "JavaScript, TypeScript, React, Angular, Vue, Svelte, Sass, Tailwind, "
            + "PHP, WordPress, Python y programas Java.</body></html>");
    private final JPanel regla = new JPanel();
    private final JPanel filaApoyo = new JPanel(new BorderLayout());

    Bienvenida(Acciones acciones) {
        super(new GridBagLayout());
        setBackground(TemaInterfaz.EDITOR);
        JPanel columna = new JPanel();
        columna.setOpaque(false);
        columna.setLayout(new BoxLayout(columna, BoxLayout.Y_AXIS));
        columna.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

        titulo.setAlignmentX(LEFT_ALIGNMENT);

        regla.setBackground(TemaInterfaz.ACENTO);
        regla.setMaximumSize(new Dimension(48, 3));
        regla.setPreferredSize(new Dimension(48, 3));
        regla.setAlignmentX(LEFT_ALIGNMENT);
        sub.setForeground(TemaInterfaz.TENUE);
        sub.setAlignmentX(LEFT_ALIGNMENT);

        columna.add(titulo);
        columna.add(Box.createVerticalStrut(10));
        columna.add(regla);
        columna.add(Box.createVerticalStrut(16));
        columna.add(sub);
        columna.add(Box.createVerticalStrut(22));
        columna.add(fila("Nuevo proyecto", Atajos.texto(KeyEvent.VK_N, true), acciones::proyecto));
        columna.add(fila("Nuevo proyecto vacío", "", acciones::proyectoVacio));
        columna.add(fila("Abrir carpeta", Atajos.texto(KeyEvent.VK_O, true), acciones::carpeta));
        columna.add(fila("Abrir archivo", Atajos.texto(KeyEvent.VK_O, false), acciones::archivo));
        columna.add(fila("Nuevo archivo", Atajos.texto(KeyEvent.VK_N, false), acciones::nuevo));
        columna.add(fila("Ir a archivo", Atajos.texto(KeyEvent.VK_P, false), acciones::paleta));
        columna.add(fila("Comandos", Atajos.texto(KeyEvent.VK_P, true), acciones::comandos));
        columna.add(fila("Buscar", Atajos.texto(KeyEvent.VK_F, false), acciones::buscar));
        columna.add(fila("Consola", Atajos.texto(KeyEvent.VK_J, false), acciones::consola));
        columna.add(fila("Complementos", Atajos.texto(KeyEvent.VK_X, true), acciones::complementos));
        columna.add(fila("Elegir lenguaje", "", acciones::oficio));
        columna.add(fila("Sala de música", "", acciones::sala));
        filaApoyo.setOpaque(false);
        filaApoyo.setAlignmentX(LEFT_ALIGNMENT);
        filaApoyo.setMaximumSize(new Dimension(460, 34));
        JButton apoyo = new JButton("♥  Códice lo hace una persona. Si te sirve, puedes apoyarlo.");
        apoyo.putClientProperty("JButton.buttonType", "borderless");
        apoyo.setContentAreaFilled(false);
        apoyo.setHorizontalAlignment(SwingConstants.LEFT);
        apoyo.setFont(apoyo.getFont().deriveFont(12f));
        apoyo.setForeground(TemaInterfaz.TENUE);
        apoyo.getModel().addChangeListener(e -> apoyo.setForeground(
                apoyo.getModel().isRollover() ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE));
        apoyo.addActionListener(e -> acciones.apoyo());
        filaApoyo.add(apoyo, BorderLayout.CENTER);
        filaApoyo.setVisible(false);
        columna.add(Box.createVerticalStrut(18));
        columna.add(filaApoyo);
        add(columna);
    }

    /** Muestra la línea de apoyo solo si hay una forma de apoyar configurada. */
    void apoyo(boolean visible) {
        filaApoyo.setVisible(visible);
    }

    void repintar() {
        setBackground(TemaInterfaz.EDITOR);
        titulo.repaint();
        sub.setForeground(TemaInterfaz.TENUE);
        regla.setBackground(TemaInterfaz.ACENTO);
        pintarFilas(this);
    }

    private static void pintarFilas(java.awt.Container padre) {
        for (java.awt.Component hijo : padre.getComponents()) {
            if (hijo instanceof JButton boton) {
                boton.setForeground(TemaInterfaz.TEXTO);
            } else if (hijo instanceof JLabel etiqueta && etiqueta != null) {
                if (etiqueta.getFont().getSize() < 20) {
                    etiqueta.setForeground(TemaInterfaz.TENUE);
                }
            } else if (hijo instanceof java.awt.Container contenedor) {
                pintarFilas(contenedor);
            }
        }
    }

    private static JPanel fila(String nombre, String atajo, Runnable accion) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(460, 30));
        fila.setAlignmentX(LEFT_ALIGNMENT);
        JButton boton = new JButton(nombre);
        boton.putClientProperty("JButton.buttonType", "borderless");
        // Sin fondo: en los temas claros el botón pintaba franjas grises. Al pasar, cambia de color.
        boton.setContentAreaFilled(false);
        boton.getModel().addChangeListener(e -> boton.setForeground(
                boton.getModel().isRollover() ? TemaInterfaz.ACENTO : TemaInterfaz.TEXTO));
        boton.setHorizontalAlignment(SwingConstants.LEFT);
        boton.setForeground(TemaInterfaz.TEXTO);
        boton.addActionListener(e -> accion.run());
        JLabel tecla = new JLabel(atajo);
        tecla.setForeground(TemaInterfaz.TENUE);
        fila.add(boton, BorderLayout.CENTER);
        fila.add(tecla, BorderLayout.EAST);
        return fila;
    }
}
