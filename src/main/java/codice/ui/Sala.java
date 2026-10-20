package codice.ui;

import codice.TemaInterfaz;
import codice.comun.Html;
import codice.sala.Reproductor;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * La Sala de música: un reproductor dentro de Códice. Trae «Noches de código» (compuesta por Códice, sin
 * copyright) y toca las canciones propias que dejes en ~/.codice/musica, por ejemplo las que haces con Suno.
 * Puede acompañar al pomodoro: suena en el foco y se pausa en el descanso.
 */
final class Sala {
    /** Lo que la Sala necesita de la ventana: el ajuste de acompañar el pomodoro. */
    interface Anfitrion {
        boolean acompanarPomodoro();

        void acompanarPomodoro(boolean valor);
    }

    private static JDialog abierta;

    private Sala() {
    }

    static void mostrar(Frame frame) {
        mostrar(frame, null);
    }

    static void mostrar(Frame frame, Anfitrion anfitrion) {
        if (abierta != null && abierta.isDisplayable()) {
            abierta.toFront();
            return;
        }
        Reproductor r = Reproductor.unico();
        r.actualizarLista();
        JDialog dialogo = new JDialog(frame, "Sala de música", false);
        abierta = dialogo;

        Portada portada = new Portada(r);
        JLabel titulo = new JLabel(" ");
        titulo.setFont(TemaInterfaz.fuenteMarca(22));
        titulo.setForeground(TemaInterfaz.TEXTO);
        JLabel autor = new JLabel(" ");
        autor.setForeground(TemaInterfaz.TENUE);

        JSlider avance = new JSlider(0, 1000, 0);
        avance.setOpaque(false);
        avance.setFocusable(false);
        JLabel tiempo = new JLabel("0:00");
        JLabel total = new JLabel("0:00");
        for (JLabel l : new JLabel[] {tiempo, total}) {
            l.setFont(TemaInterfaz.fuenteMono(11));
            l.setForeground(TemaInterfaz.TENUE);
        }
        boolean[] arrastrando = {false};
        avance.addChangeListener(e -> {
            arrastrando[0] = avance.getValueIsAdjusting();
            if (!avance.getValueIsAdjusting() && Math.abs(avance.getValue() / 1000.0 * r.duracion() - r.segundos()) > 1.2) {
                r.buscarSegundo(avance.getValue() / 1000.0 * r.duracion());
            }
        });
        JPanel filaAvance = new JPanel(new BorderLayout(8, 0));
        filaAvance.setOpaque(false);
        filaAvance.add(tiempo, BorderLayout.WEST);
        filaAvance.add(avance, BorderLayout.CENTER);
        filaAvance.add(total, BorderLayout.EAST);

        Redondo anterior = new Redondo("⏮", 40, false);
        Redondo play = new Redondo("▶", 56, true);
        Redondo siguiente = new Redondo("⏭", 40, false);
        anterior.addActionListener(e -> r.anterior());
        play.addActionListener(e -> r.alternar());
        siguiente.addActionListener(e -> r.siguiente());
        JSlider volumen = new JSlider(0, 100, Math.round(r.volumen() * 100));
        volumen.setOpaque(false);
        volumen.setFocusable(false);
        volumen.setPreferredSize(new Dimension(110, 24));
        volumen.addChangeListener(e -> r.volumen(volumen.getValue() / 100f));
        JLabel parlante = new JLabel("🔈");
        parlante.setForeground(TemaInterfaz.TENUE);
        JPanel controles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controles.setOpaque(false);
        controles.add(anterior);
        controles.add(play);
        controles.add(siguiente);
        controles.add(javax.swing.Box.createHorizontalStrut(14));
        controles.add(parlante);
        controles.add(volumen);

        JCheckBox pomodoro = new JCheckBox("Acompañar el pomodoro: suena en el foco, se pausa en el descanso");
        pomodoro.setOpaque(false);
        pomodoro.setForeground(TemaInterfaz.TEXTO);
        pomodoro.setFont(pomodoro.getFont().deriveFont(12f));
        pomodoro.setVisible(anfitrion != null);
        if (anfitrion != null) {
            pomodoro.setSelected(anfitrion.acompanarPomodoro());
            pomodoro.addActionListener(e -> anfitrion.acompanarPomodoro(pomodoro.isSelected()));
        }
        JLabel aviso = new JLabel(" ");
        aviso.setForeground(TemaInterfaz.PELIGRO);
        aviso.setFont(aviso.getFont().deriveFont(12f));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new javax.swing.BoxLayout(info, javax.swing.BoxLayout.Y_AXIS));
        for (JComponent c : new JComponent[] {titulo, autor, filaAvance, controles, pomodoro, aviso}) {
            c.setAlignmentX(0f);
            info.add(c);
            info.add(javax.swing.Box.createVerticalStrut(c == autor ? 18 : 8));
        }

        // Lista de canciones.
        DefaultListModel<Reproductor.Pista> modelo = new DefaultListModel<>();
        JList<Reproductor.Pista> lista = new JList<>(modelo);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setBackground(TemaInterfaz.FONDO);
        lista.setFixedCellHeight(34);
        lista.setCellRenderer((l, p, i, marcado, foco) -> fila(p, i == r.indice(), r.sonando(), marcado));
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = lista.locationToIndex(e.getPoint());
                if (i >= 0 && e.getClickCount() == 2) {
                    r.elegir(i);
                    r.tocar();
                }
            }
        });
        JScrollPane scrollLista = new JScrollPane(lista);
        scrollLista.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        scrollLista.setPreferredSize(new Dimension(100, 150));

        JButton agregar = new JButton("Agregar canciones…");
        agregar.addActionListener(e -> agregar(dialogo, r, aviso));
        JButton carpeta = new JButton("Abrir carpeta");
        carpeta.addActionListener(e -> abrirCarpeta(aviso));
        JLabel ayuda = new JLabel("<html>¿Haces música con <b>Suno</b>? Descárgala en MP3 o WAV y agrégala aquí. "
                + "Doble clic para tocar.</html>");
        ayuda.setForeground(TemaInterfaz.TENUE);
        ayuda.setFont(ayuda.getFont().deriveFont(12f));
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        botones.setOpaque(false);
        botones.add(carpeta);
        botones.add(agregar);
        JPanel pie = new JPanel(new BorderLayout(10, 0));
        pie.setOpaque(false);
        pie.add(ayuda, BorderLayout.CENTER);
        pie.add(botones, BorderLayout.EAST);

        JPanel arriba = new JPanel(new BorderLayout(22, 0));
        arriba.setOpaque(false);
        arriba.add(portada, BorderLayout.WEST);
        arriba.add(info, BorderLayout.CENTER);
        JPanel abajo = new JPanel(new BorderLayout(0, 10));
        abajo.setOpaque(false);
        abajo.add(scrollLista, BorderLayout.CENTER);
        abajo.add(pie, BorderLayout.SOUTH);

        JPanel raiz = new JPanel(new BorderLayout(0, 18));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(22, 22, 18, 22));
        raiz.add(arriba, BorderLayout.NORTH);
        raiz.add(abajo, BorderLayout.CENTER);

        Runnable refrescar = () -> {
            Reproductor.Pista p = r.pista();
            titulo.setText(p.titulo());
            autor.setText(p.propia() ? "Tu música" : "Compuesta por Códice · sin copyright");
            play.texto(r.sonando() ? "⏸" : "▶");
            aviso.setText(r.error().isEmpty() ? " " : r.error());
            if (modelo.size() != r.lista().size() || (modelo.size() > 0 && !modelo.get(modelo.size() - 1)
                    .equals(r.lista().get(r.lista().size() - 1)))) {
                modelo.clear();
                r.lista().forEach(modelo::addElement);
            }
            lista.repaint();
        };
        Runnable oyente = () -> SwingUtilities.invokeLater(refrescar);
        r.alCambiar(oyente);
        refrescar.run();

        Timer reloj = new Timer(50, e -> {
            portada.repaint();
            if (!arrastrando[0]) {
                double d = r.duracion();
                avance.setValue(d <= 0 ? 0 : (int) Math.round(r.segundos() / d * 1000));
            }
            tiempo.setText(reloj(r.segundos()));
            total.setText(reloj(r.duracion()));
        });
        reloj.start();
        dialogo.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                reloj.stop();
                abierta = null;
            }
        });

        dialogo.setContentPane(raiz);
        dialogo.setSize(720, 560);
        dialogo.setMinimumSize(new Dimension(620, 480));
        dialogo.setLocationRelativeTo(frame);
        dialogo.setVisible(true);
    }

    static void cerrar() {
        Reproductor.unico().pausar();
    }

    private static String reloj(double segundos) {
        int s = (int) Math.max(0, Math.round(segundos));
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    private static void agregar(JDialog padre, Reproductor r, JLabel aviso) {
        FileDialog selector = new FileDialog(padre, "Agregar canciones", FileDialog.LOAD);
        selector.setMultipleMode(true);
        selector.setFilenameFilter((dir, nombre) -> Reproductor.EXTENSIONES.stream()
                .anyMatch(ext -> nombre.toLowerCase().endsWith("." + ext)));
        selector.setVisible(true);
        File[] elegidos = selector.getFiles();
        if (elegidos.length == 0) {
            return;
        }
        try {
            Path destino = Files.createDirectories(Reproductor.carpeta());
            for (File f : elegidos) {
                Files.copy(f.toPath(), destino.resolve(f.getName()), StandardCopyOption.REPLACE_EXISTING);
            }
            r.actualizarLista();
            aviso.setForeground(TemaInterfaz.EXITO);
            aviso.setText(elegidos.length == 1 ? "Agregada. ♪" : elegidos.length + " canciones agregadas. ♪");
        } catch (IOException e) {
            aviso.setForeground(TemaInterfaz.PELIGRO);
            aviso.setText("No pude copiar: " + e.getMessage());
        }
    }

    private static void abrirCarpeta(JLabel aviso) {
        try {
            Path carpeta = Files.createDirectories(Reproductor.carpeta());
            Desktop.getDesktop().open(carpeta.toFile());
            aviso.setForeground(TemaInterfaz.TENUE);
            aviso.setText("Suelta tus canciones en esa carpeta y vuelve a abrir la Sala.");
        } catch (IOException | UnsupportedOperationException e) {
            aviso.setText("No pude abrir la carpeta: " + Reproductor.carpeta());
        }
    }

    private static JComponent fila(Reproductor.Pista p, boolean actual, boolean sonando, boolean marcado) {
        JPanel celda = new JPanel(new BorderLayout(10, 0));
        celda.setOpaque(true);
        celda.setBackground(marcado ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        JLabel icono = new JLabel(actual && sonando ? "♫" : "♪");
        icono.setForeground(actual ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
        JLabel nombre = new JLabel("<html>" + (actual ? "<b>" : "") + Html.escapar(p.titulo()) + (actual ? "</b>" : "")
                + "</html>");
        nombre.setForeground(TemaInterfaz.TEXTO);
        JLabel autor = new JLabel(p.propia() ? "Tuya" : "Códice");
        autor.setForeground(TemaInterfaz.TENUE);
        autor.setFont(autor.getFont().deriveFont(11.5f));
        celda.add(icono, BorderLayout.WEST);
        celda.add(nombre, BorderLayout.CENTER);
        celda.add(autor, BorderLayout.EAST);
        return celda;
    }

    /** Botón redondo para los controles; el de play va con el degradado de la marca. */
    private static final class Redondo extends JButton {
        private final int lado;
        private final boolean principal;
        private String texto;

        Redondo(String texto, int lado, boolean principal) {
            this.texto = texto;
            this.lado = lado;
            this.principal = principal;
            setPreferredSize(new Dimension(lado, lado));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(texto);
        }

        void texto(String nuevo) {
            texto = nuevo;
            getAccessibleContext().setAccessibleName(nuevo.equals("⏸") ? "Pausar" : "Reproducir");
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            boolean encima = getModel().isRollover();
            if (principal) {
                g2.setPaint(new GradientPaint(0, 0, new Color(0xFFC6DD), lado, lado, new Color(0xFF8A6B)));
            } else {
                g2.setColor(encima ? TemaInterfaz.MARCA : TemaInterfaz.ELEVADO);
            }
            float k = getModel().isPressed() ? 0.92f : 1f;
            float d = lado * k;
            g2.fill(new Ellipse2D.Float((getWidth() - d) / 2, (getHeight() - d) / 2, d, d));
            g2.setColor(principal ? new Color(0x2A0F1F) : TemaInterfaz.TEXTO);
            g2.setFont(getFont().deriveFont(Font.PLAIN, lado * 0.36f));
            java.awt.FontMetrics fm = g2.getFontMetrics();
            g2.drawString(texto, (getWidth() - fm.stringWidth(texto)) / 2f + (texto.equals("▶") ? 2 : 0),
                    (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
            g2.dispose();
        }
    }

    /** La portada: la noche de Códice, un vinilo que gira mientras suena y barras que siguen la música. */
    private static final class Portada extends JComponent {
        private final Reproductor r;
        private final float[] barras = new float[18];
        private double giro;

        Portada(Reproductor r) {
            this.r = r;
            setPreferredSize(new Dimension(220, 220));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int lado = Math.min(getWidth(), getHeight());
            RoundRectangle2D marco = new RoundRectangle2D.Float(0, 0, lado, lado, 28, 28);
            int semilla = r.pista().titulo().hashCode();
            Color arriba = new Color(0x1C1438);
            Color abajo = new Color(0x0C0816);
            g2.setPaint(new GradientPaint(0, 0, arriba, 0, lado, abajo));
            g2.fill(marco);
            g2.setClip(marco);
            Color tinte = r.pista().propia()
                    ? Color.getHSBColor(((semilla >>> 3) % 360) / 360f, 0.55f, 1f) : new Color(0xFF7FB0);
            g2.setPaint(new RadialGradientPaint(lado * 0.5f, lado * 0.95f, lado * 0.8f, new float[] {0f, 1f},
                    new Color[] {new Color(tinte.getRed(), tinte.getGreen(), tinte.getBlue(), 110),
                            new Color(tinte.getRed(), tinte.getGreen(), tinte.getBlue(), 0)}));
            g2.fill(marco);
            java.util.Random estrellas = new java.util.Random(semilla);
            for (int i = 0; i < 26; i++) {
                float x = estrellas.nextFloat() * lado;
                float y = estrellas.nextFloat() * lado * 0.6f;
                float rr = 0.6f + estrellas.nextFloat() * 1.4f;
                g2.setColor(new Color(255, 245, 235, 60 + estrellas.nextInt(150)));
                g2.fill(new Ellipse2D.Float(x, y, rr * 2, rr * 2));
            }

            // Vinilo.
            if (r.sonando()) {
                giro += 0.05;
            }
            float cx = lado / 2f;
            float cy = lado * 0.43f;
            float radio = lado * 0.3f;
            g2.setColor(new Color(0x111018));
            g2.fill(new Ellipse2D.Float(cx - radio, cy - radio, radio * 2, radio * 2));
            g2.setStroke(new BasicStroke(1f));
            for (int i = 1; i <= 6; i++) {
                float rs = radio * (0.45f + i * 0.085f);
                g2.setColor(new Color(255, 255, 255, 14));
                g2.draw(new Ellipse2D.Float(cx - rs, cy - rs, rs * 2, rs * 2));
            }
            g2.setColor(new Color(255, 255, 255, 40));
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new java.awt.geom.Arc2D.Float(cx - radio * 0.8f, cy - radio * 0.8f, radio * 1.6f, radio * 1.6f,
                    (float) Math.toDegrees(giro) % 360, 40, java.awt.geom.Arc2D.OPEN));
            float etiqueta = radio * 0.42f;
            g2.setPaint(new GradientPaint(cx - etiqueta, cy - etiqueta, new Color(0xFFC6DD), cx + etiqueta,
                    cy + etiqueta, tinte));
            g2.fill(new Ellipse2D.Float(cx - etiqueta, cy - etiqueta, etiqueta * 2, etiqueta * 2));
            g2.setColor(new Color(0x2A0F1F));
            g2.setFont(TemaInterfaz.fuenteMarca(Math.round(etiqueta * 0.9f)));
            java.awt.FontMetrics fm = g2.getFontMetrics();
            g2.drawString("ó", cx - fm.stringWidth("ó") / 2f, cy + fm.getAscent() / 3f);

            // Barras que siguen la música.
            float nivel = r.nivel();
            java.util.Random azar = new java.util.Random(System.currentTimeMillis() / 90);
            int n = barras.length;
            float ancho = (lado - 40f) / n;
            for (int i = 0; i < n; i++) {
                float meta = r.sonando() ? nivel * (0.35f + 0.65f * azar.nextFloat())
                        * (float) (0.6 + 0.4 * Math.sin(i * 0.7 + giro * 3)) : 0.04f;
                barras[i] += (meta - barras[i]) * 0.35f;
                float alto = 4 + barras[i] * lado * 0.32f;
                float x = 20 + i * ancho;
                g2.setPaint(new GradientPaint(0, lado - 18 - alto, new Color(0xFFC6DD), 0, lado - 18, tinte));
                g2.fill(new RoundRectangle2D.Float(x + 1.5f, lado - 18 - alto, ancho - 3, alto, 4, 4));
            }
            g2.dispose();
        }
    }
}
