package codice.ui;

import codice.TemaInterfaz;
import codice.sala.Motor;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.net.URI;
import javax.sound.sampled.LineUnavailableException;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.Timer;

/** Escucha piezas instrumentales compuestas por Códice, y abre la página de HolaBeats. */
final class Sala {
    private Sala() {
    }

    static void mostrar(Frame frame) {
        Motor motor = Motor.unico();
        JDialog dialogo = new JDialog(frame, "Sala", false);
        JLabel estado = new JLabel(motor.sonando() ? "Sonando" : "En silencio");
        estado.setForeground(TemaInterfaz.TENUE);
        JButton escuchar = new JButton(motor.sonando() ? "Pausa" : "Escuchar");
        escuchar.addActionListener(e -> {
            try {
                if (motor.sonando()) {
                    motor.pausar();
                    escuchar.setText("Escuchar");
                    estado.setText("En silencio");
                } else {
                    motor.escuchar();
                    escuchar.setText("Pausa");
                    estado.setText("Sonando · " + motor.pieza().nombre);
                }
            } catch (LineUnavailableException ex) {
                estado.setText("Este equipo no abrió el audio.");
            }
        });

        JPanel piezas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        piezas.setOpaque(false);
        ButtonGroup grupo = new ButtonGroup();
        for (Motor.Pieza pieza : Motor.Pieza.values()) {
            JToggleButton boton = new JToggleButton(pieza.nombre);
            boton.setFocusable(false);
            boton.addActionListener(e -> {
                motor.pieza(pieza);
                if (motor.sonando()) {
                    estado.setText("Sonando · " + pieza.nombre);
                }
            });
            if (pieza == motor.pieza()) {
                boton.setSelected(true);
            }
            grupo.add(boton);
            piezas.add(boton);
        }

        Compas compas = new Compas(motor);
        Timer reloj = new Timer(80, e -> compas.repaint());
        reloj.start();
        dialogo.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                reloj.stop();
            }
        });

        JSlider volumen = new JSlider(0, 100, Math.round(motor.volumen() * 100));
        volumen.addChangeListener(e -> motor.volumen(volumen.getValue() / 100f));
        JLabel volumenEtiqueta = new JLabel("Volumen");
        volumenEtiqueta.setForeground(TemaInterfaz.TENUE);

        JLabel nota = new JLabel("<html><body style='width:460px'>Estas piezas las compone Códice y no tienen copyright. "
                + "HolaBeats publica los suyos en su página: esas pistas son del autor.</body></html>");
        nota.setForeground(TemaInterfaz.TENUE);
        JButton holabeats = new JButton("Abrir HolaBeats");
        holabeats.addActionListener(e -> abrir(estado));

        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        JLabel titulo = new JLabel("Sala");
        titulo.setForeground(TemaInterfaz.TEXTO);
        titulo.setFont(titulo.getFont().deriveFont(20f));
        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(titulo, BorderLayout.NORTH);
        norte.add(estado, BorderLayout.SOUTH);
        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.add(piezas, BorderLayout.NORTH);
        centro.add(compas, BorderLayout.CENTER);
        JPanel volumenFila = new JPanel(new BorderLayout(8, 0));
        volumenFila.setOpaque(false);
        volumenFila.add(volumenEtiqueta, BorderLayout.WEST);
        volumenFila.add(volumen, BorderLayout.CENTER);
        centro.add(volumenFila, BorderLayout.SOUTH);
        JPanel sur = new JPanel(new BorderLayout(8, 8));
        sur.setOpaque(false);
        sur.add(nota, BorderLayout.CENTER);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        botones.setOpaque(false);
        botones.add(holabeats);
        botones.add(escuchar);
        sur.add(botones, BorderLayout.SOUTH);
        raiz.add(norte, BorderLayout.NORTH);
        raiz.add(centro, BorderLayout.CENTER);
        raiz.add(sur, BorderLayout.SOUTH);
        dialogo.setContentPane(raiz);
        dialogo.setSize(560, 280);
        dialogo.setLocationRelativeTo(frame);
        dialogo.setVisible(true);
    }

    static void cerrar() {
        Motor.unico().pausar();
    }

    private static void abrir(JLabel estado) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create("https://soundee.com/holabeats"));
            }
        } catch (Exception e) {
            estado.setText("No pude abrir la página de HolaBeats.");
        }
    }

    private static final class Compas extends JPanel {
        private final Motor motor;

        Compas(Motor motor) {
            this.motor = motor;
            setOpaque(false);
            setPreferredSize(new Dimension(480, 28));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int paso = motor.paso();
            int lado = 12;
            int y = (getHeight() - lado) / 2;
            int hueco = 8;
            int ancho = 16 * lado + 15 * hueco;
            int x = Math.max(0, (getWidth() - ancho) / 2);
            for (int i = 0; i < 16; i++) {
                boolean fuerte = i % 4 == 0;
                if (motor.sonando() && i == paso) {
                    g.setColor(TemaInterfaz.ACENTO);
                } else if (fuerte) {
                    g.setColor(TemaInterfaz.TEXTO);
                } else {
                    g.setColor(new Color(TemaInterfaz.TENUE.getRed(), TemaInterfaz.TENUE.getGreen(),
                            TemaInterfaz.TENUE.getBlue(), 140));
                }
                int alto = fuerte ? lado : lado - 4;
                g.fillRoundRect(x, y + (lado - alto), lado, alto, 4, 4);
                x += lado + hueco;
            }
        }
    }
}
