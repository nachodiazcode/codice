package codice.ui;

import codice.comun.Html;
import codice.TemaInterfaz;
import codice.editor.Lenguaje;
import codice.editor.TextoArchivo;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.nio.file.Path;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;

/** Pie con la campanita, el día y la hora, el lenguaje, la sangría, la codificación y el cursor. */
final class BarraEstado extends JPanel {
    private final JButton lenguaje = boton("Texto");
    private final JButton espacios = boton("Espacios: 2");
    private final JButton fin = boton("LF");
    private final JLabel codificacion = meta("UTF-8");
    private final JLabel ruta = new JLabel(" ");
    private final JLabel cursor = new JLabel("Línea 1, Columna 1");
    private final JPopupMenu menu = new JPopupMenu();
    private final Campana campana = new Campana();
    private final Corazon corazon = new Corazon();
    private final JLabel reloj = new JLabel(" ");
    private Notificaciones notificaciones;
    private Runnable alTocarCampana;
    private Consumer<Lenguaje> alElegir = l -> {
    };
    private Runnable alEspacios = () -> {
    };
    private Runnable alFin = () -> {
    };

    BarraEstado() {
        super(new BorderLayout());
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createCompoundBorder(
                TemaInterfaz.lineaSuperior(),
                BorderFactory.createEmptyBorder(0, 8, 0, 12)));
        setPreferredSize(new java.awt.Dimension(0, 28));
        ruta.setForeground(TemaInterfaz.TENUE);
        cursor.setForeground(TemaInterfaz.TEXTO);
        lenguaje.addActionListener(e -> menu.show(lenguaje, 0, -menu.getPreferredSize().height));
        espacios.addActionListener(e -> alEspacios.run());
        fin.addActionListener(e -> alFin.run());
        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        izquierda.setOpaque(false);
        campana.addActionListener(e -> mostrarNotas());
        reloj.setForeground(TemaInterfaz.TENUE);
        reloj.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 10));
        izquierda.add(campana);
        izquierda.add(reloj);
        izquierda.add(lenguaje);
        izquierda.add(espacios);
        izquierda.add(codificacion);
        izquierda.add(fin);
        add(izquierda, BorderLayout.WEST);
        add(ruta, BorderLayout.CENTER);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        derecha.setOpaque(false);
        corazon.setVisible(false);
        derecha.add(corazon);
        derecha.add(cursor);
        add(derecha, BorderLayout.EAST);
        armarMenu();
        mostrar(null, null);
        tic();
        new javax.swing.Timer(15_000, e -> tic()).start();
    }

    private static final java.time.format.DateTimeFormatter FORMATO =
            java.time.format.DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", new java.util.Locale("es"));

    private void tic() {
        String texto = java.time.LocalDateTime.now().format(FORMATO).replace(".", "");
        reloj.setText(texto);
    }

    /** El corazón discreto de «Apoyar a Códice»; sin acción, no se ve. */
    void apoyo(Runnable accion) {
        corazon.alTocar(accion == null ? () -> { } : accion);
        corazon.setVisible(accion != null);
    }

    void usar(Notificaciones n) {
        notificaciones = n;
        n.alCambiar(() -> {
            int antes = campana.cuenta;
            campana.cuenta = n.sinLeer();
            if (campana.cuenta > antes) {
                campana.parpadear();
            }
            campana.repaint();
        });
    }

    /** Qué hace la campanita al tocarla; sin esto, muestra una lista flotante. */
    void alTocarCampana(Runnable accion) {
        alTocarCampana = accion;
    }

    private void mostrarNotas() {
        if (alTocarCampana != null) {
            alTocarCampana.run();
            return;
        }
        if (notificaciones == null) {
            return;
        }
        JPopupMenu lista = new JPopupMenu();
        java.util.List<Notificaciones.Nota> notas = notificaciones.notas();
        if (notas.isEmpty()) {
            JMenuItem vacio = new JMenuItem("Sin notificaciones por ahora.");
            vacio.setEnabled(false);
            lista.add(vacio);
        }
        java.time.format.DateTimeFormatter hora = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        for (Notificaciones.Nota nota : notas) {
            JMenuItem item = new JMenuItem("<html><font color='#" + Html.hex(TemaInterfaz.TENUE) + "'>"
                    + nota.cuando().format(hora) + "</font>&nbsp;&nbsp;"
                    + nota.texto().replace("&", "&amp;").replace("<", "&lt;") + "</html>");
            if (nota.accion() != null) {
                item.addActionListener(e -> nota.accion().run());
            }
            lista.add(item);
        }
        if (!notas.isEmpty()) {
            lista.addSeparator();
            JMenuItem limpiar = new JMenuItem("Borrar todas");
            limpiar.addActionListener(e -> notificaciones.limpiar());
            lista.add(limpiar);
        }
        notificaciones.leidas();
        lista.show(campana, 0, -lista.getPreferredSize().height);
    }


    /** Una campanita dibujada: con número cuando hay notas sin leer y un parpadeo de 5 segundos al llegar. */
    private static final class Campana extends JButton {
        int cuenta;
        private long parpadeoHasta;
        private final javax.swing.Timer latido = new javax.swing.Timer(250, e -> {
            if (System.currentTimeMillis() > parpadeoHasta) {
                ((javax.swing.Timer) e.getSource()).stop();
            }
            repaint();
        });

        Campana() {
            putClientProperty("JButton.buttonType", "borderless");
            setContentAreaFilled(false);
            setFocusable(false);
            setToolTipText("Notificaciones");
            setPreferredSize(new java.awt.Dimension(34, 22));
        }

        void parpadear() {
            parpadeoHasta = System.currentTimeMillis() + 5000;
            latido.start();
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            super.paintComponent(graphics);
            java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            int cx = 13;
            int cy = getHeight() / 2;
            boolean apagada = System.currentTimeMillis() < parpadeoHasta
                    && (System.currentTimeMillis() / 250) % 2 == 1;
            java.awt.Color color = cuenta > 0 ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE;
            g.setColor(apagada ? TemaInterfaz.LINEA : color);
            java.awt.geom.Path2D c = new java.awt.geom.Path2D.Double();
            c.moveTo(cx - 6, cy + 4);
            c.quadTo(cx - 5, cy + 1, cx - 5, cy - 2);
            c.quadTo(cx - 5, cy - 7, cx, cy - 7);
            c.quadTo(cx + 5, cy - 7, cx + 5, cy - 2);
            c.quadTo(cx + 5, cy + 1, cx + 6, cy + 4);
            c.closePath();
            g.fill(c);
            g.fillOval(cx - 2, cy + 4, 4, 4);
            if (cuenta > 0) {
                String n = cuenta > 9 ? "9+" : String.valueOf(cuenta);
                g.setFont(getFont().deriveFont(java.awt.Font.BOLD, 9f));
                int w = Math.max(12, g.getFontMetrics().stringWidth(n) + 6);
                g.setColor(TemaInterfaz.ACENTO);
                g.fillRoundRect(cx + 3, cy - 10, w, 12, 12, 12);
                g.setColor(TemaInterfaz.FONDO);
                g.drawString(n, cx + 3 + (w - g.getFontMetrics().stringWidth(n)) / 2, cy - 1);
            }
            g.dispose();
        }
    }

    void alElegirLenguaje(Consumer<Lenguaje> consumidor) {
        alElegir = consumidor;
    }

    void alCiclarEspacios(Runnable accion) {
        alEspacios = accion;
    }

    void alCiclarFin(Runnable accion) {
        alFin = accion;
    }

    void repintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createCompoundBorder(
                TemaInterfaz.lineaSuperior(),
                BorderFactory.createEmptyBorder(0, 8, 0, 12)));
        ruta.setForeground(TemaInterfaz.TENUE);
        cursor.setForeground(TemaInterfaz.TEXTO);
        reloj.setForeground(TemaInterfaz.TENUE);
    }

    void mostrar(Documento documento, Path carpeta) {
        boolean hay = documento != null;
        lenguaje.setEnabled(hay);
        espacios.setEnabled(hay);
        fin.setEnabled(hay);
        if (!hay) {
            lenguaje.setText("Códice");
            espacios.setText(" ");
            codificacion.setText(" ");
            fin.setText(" ");
            ruta.setText(" ");
            cursor.setText(" ");
            return;
        }
        lenguaje.setText(documento.lenguaje.etiqueta(documento.ruta)
                + (documento.modoRecortado() ? " · " + documento.nivel.etiqueta : ""));
        espacios.setText("Espacios: " + documento.area.getTabSize());
        codificacion.setText(documento.codificacion);
        fin.setText(TextoArchivo.nombreFin(documento.finLinea));
        cursor.setText("Línea " + (documento.area.getCaretLineNumber() + 1)
                + ", Columna " + columna(documento)
                + (documento.cursores.activo() ? " · " + documento.cursores.cantidad() + " cursores" : ""));
        if (documento.ruta == null) {
            ruta.setText(" sin guardar");
        } else if (carpeta != null && documento.ruta.startsWith(carpeta)) {
            ruta.setText("  " + carpeta.relativize(documento.ruta).toString().replace('\\', '/'));
        } else {
            ruta.setText("  " + documento.ruta);
        }
        for (java.awt.Component c : menu.getComponents()) {
            if (c instanceof JRadioButtonMenuItem item && item.getClientProperty("lenguaje") == documento.lenguaje) {
                item.setSelected(true);
            }
        }
    }

    /** Un mensaje breve en lugar de la ruta; después se llama a {@code restaurar}. */
    void aviso(String texto, Runnable restaurar) {
        ruta.setText("  " + texto);
        if (restaurar != null) {
            javax.swing.Timer reloj = new javax.swing.Timer(3500, e -> restaurar.run());
            reloj.setRepeats(false);
            reloj.start();
        }
    }

    private static int columna(Documento documento) {
        try {
            int pos = documento.area.getCaretPosition();
            int inicio = documento.area.getLineStartOffset(documento.area.getLineOfOffset(pos));
            return pos - inicio + 1;
        } catch (javax.swing.text.BadLocationException e) {
            return 1;
        }
    }

    private void armarMenu() {
        ButtonGroup grupo = new ButtonGroup();
        String anterior = "";
        for (Lenguaje lenguaje : Lenguaje.values()) {
            if (!lenguaje.grupo.equals(anterior)) {
                if (!anterior.isEmpty()) {
                    menu.addSeparator();
                }
                JMenuItem titulo = new JMenuItem(lenguaje.grupo);
                titulo.setEnabled(false);
                menu.add(titulo);
                anterior = lenguaje.grupo;
            }
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(lenguaje.nombre);
            item.putClientProperty("lenguaje", lenguaje);
            item.addActionListener(e -> alElegir.accept(lenguaje));
            grupo.add(item);
            menu.add(item);
        }
    }

    private static JButton boton(String texto) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setContentAreaFilled(false);
        boton.setFocusable(false);
        boton.setForeground(TemaInterfaz.TEXTO);
        return boton;
    }

    private static JLabel meta(String texto) {
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setForeground(TemaInterfaz.TENUE);
        etiqueta.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        return etiqueta;
    }
}
