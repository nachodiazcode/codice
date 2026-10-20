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

        /** Clona un repositorio de GitHub u otro servidor git. */
        default void clonar() {
        }

        /** Abre la guía para instalar y configurar Docker. */
        default void docker() {
        }

        /** Abre Arquitectura: los patrones de diseño del proyecto. */
        default void patrones() {
        }

        /** Abre todas las guías paso a paso. */
        default void guias() {
        }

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
        JPanel empezar = seccion("EMPEZAR");
        empezar.add(fila("Nuevo proyecto", Atajos.texto(KeyEvent.VK_N, true), acciones::proyecto));
        empezar.add(fila("Nuevo proyecto vacío", "", acciones::proyectoVacio));
        empezar.add(fila("Clonar proyecto", "", acciones::clonar));
        empezar.add(fila("Abrir carpeta", Atajos.texto(KeyEvent.VK_O, true), acciones::carpeta));
        empezar.add(fila("Abrir archivo", Atajos.texto(KeyEvent.VK_O, false), acciones::archivo));
        empezar.add(fila("Nuevo archivo", Atajos.texto(KeyEvent.VK_N, false), acciones::nuevo));
        empezar.add(Box.createVerticalStrut(14));
        empezar.add(titular("APRENDER"));
        empezar.add(fila("Instalar y configurar Docker", "", acciones::docker));
        empezar.add(fila("Patrones de diseño", Atajos.texto(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_A,
                Atajos.MENU | KeyEvent.ALT_DOWN_MASK)),
                acciones::patrones));
        empezar.add(fila("Guías paso a paso", "", acciones::guias));

        JPanel herramientas = seccion("HERRAMIENTAS");
        herramientas.add(fila("Ir a archivo", Atajos.texto(KeyEvent.VK_P, false), acciones::paleta));
        herramientas.add(fila("Comandos", Atajos.texto(KeyEvent.VK_P, true), acciones::comandos));
        herramientas.add(fila("Buscar", Atajos.texto(KeyEvent.VK_F, false), acciones::buscar));
        herramientas.add(fila("Consola", Atajos.texto(KeyEvent.VK_J, false), acciones::consola));
        herramientas.add(fila("Complementos", Atajos.texto(KeyEvent.VK_X, true), acciones::complementos));
        herramientas.add(fila("Elegir lenguaje", "", acciones::oficio));
        herramientas.add(fila("Sala de música", "", acciones::sala));

        JPanel columnas = new JPanel(new java.awt.GridLayout(1, 2, 44, 0));
        columnas.setOpaque(false);
        columnas.setAlignmentX(LEFT_ALIGNMENT);
        columnas.add(empezar);
        columnas.add(herramientas);
        columnas.setMaximumSize(new Dimension(780, Integer.MAX_VALUE));
        columna.add(columnas);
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

    private static JPanel seccion(String titulo) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(titular(titulo));
        return p;
    }

    private static Titulo titular(String texto) {
        Titulo l = new Titulo(texto);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    /** El título chico de cada grupo: tenue, en mayúsculas, con aire abajo. */
    private static final class Titulo extends JLabel {
        Titulo(String texto) {
            super(texto);
            setFont(getFont().deriveFont(java.awt.Font.BOLD, 10.5f));
            setForeground(TemaInterfaz.TENUE);
            setBorder(BorderFactory.createEmptyBorder(0, 14, 6, 0));
        }
    }

    private static JPanel fila(String nombre, String atajo, Runnable accion) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(370, 30));
        fila.setPreferredSize(new Dimension(340, 30));
        fila.setMinimumSize(new Dimension(200, 30));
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
