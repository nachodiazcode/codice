package codice.ui;

import codice.TemaInterfaz;
import codice.tema.Paleta;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.ListSelectionModel;

/**
 * Configuración: lo que se puede cambiar de Códice, con tarjetas que muestran el resultado antes de elegirlo.
 * Todo se aplica al instante; no hay botón «Aplicar».
 */
final class VentanaAjustes {
    /** Lo que esta ventana lee y cambia de la aplicación. */
    interface Anfitrion {
        String tema();

        void tema(String id);

        String tipografia();

        void tipografia(String cual);

        int fuente();

        void fuente(int puntos);

        String estiloBarra();

        void estiloBarra(String estilo);

        boolean franja();

        void franja(boolean visible);

        boolean mapa();

        void mapa(boolean visible);

        boolean autocompletar();

        void autocompletar(boolean activo);

        boolean modoIa();

        void modoIa(boolean ia);

        boolean aprender();

        void aprender(boolean activo);

        void pedirClaveIa();

        void abrirAtajos();

        void abrirTiempo();

        void abrirApoyo();

        boolean hayApoyo();
    }

    private static VentanaAjustes abierta;

    private final Anfitrion host;
    private final JDialog dialogo;
    private final CardLayout cartas = new CardLayout();
    private final JPanel contenido = new JPanel(cartas);
    private final List<Tarjeta> temas = new ArrayList<>();
    private final List<Tarjeta> letras = new ArrayList<>();
    private final JLabel muestraTamano = new JLabel();

    private VentanaAjustes(Frame padre, Anfitrion host) {
        this.host = host;
        dialogo = new JDialog(padre, "Configuración", false);
        dialogo.setContentPane(raiz());
        dialogo.setSize(820, 600);
        dialogo.setMinimumSize(new Dimension(680, 460));
        dialogo.setLocationRelativeTo(padre);
        dialogo.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                abierta = null;
            }
        });
    }

    static void mostrar(Frame padre, Anfitrion host) {
        if (abierta != null) {
            abierta.dialogo.dispose();
        }
        abierta = new VentanaAjustes(padre, host);
        abierta.dialogo.setVisible(true);
    }

    /** Si la ventana está abierta (por ejemplo tras cambiar de tema), la rehace con los colores nuevos. */
    static void refrescar(Frame padre, Anfitrion host) {
        if (abierta != null) {
            mostrar(padre, host);
        }
    }

    // ---------------------------------------------------------------- estructura

    private JPanel raiz() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(TemaInterfaz.FONDO);
        String[] categorias = {"Apariencia", "Editor", "Tiempo", "Atajos", "Acerca de Códice"};
        DefaultListModel<String> modelo = new DefaultListModel<>();
        for (String c : categorias) {
            modelo.addElement(c);
        }
        JList<String> lista = new JList<>(modelo);
        lista.setBackground(TemaInterfaz.FONDO);
        lista.setForeground(TemaInterfaz.TEXTO);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setFixedCellHeight(38);
        lista.setBorder(BorderFactory.createEmptyBorder(14, 10, 10, 10));
        lista.setCellRenderer((l, valor, i, sel, foco) -> {
            JLabel etiqueta = new JLabel("   " + valor);
            etiqueta.setOpaque(true);
            etiqueta.setFont(etiqueta.getFont().deriveFont(sel ? Font.BOLD : Font.PLAIN, 14f));
            etiqueta.setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
            etiqueta.setForeground(sel ? TemaInterfaz.TEXTO : TemaInterfaz.TENUE);
            return etiqueta;
        });
        lista.addListSelectionListener(e -> cartas.show(contenido, categorias[Math.max(0, lista.getSelectedIndex())]));
        JScrollPane izquierda = new JScrollPane(lista);
        izquierda.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, TemaInterfaz.LINEA));
        izquierda.setPreferredSize(new Dimension(190, 0));
        izquierda.getViewport().setBackground(TemaInterfaz.FONDO);
        p.add(izquierda, BorderLayout.WEST);

        contenido.setOpaque(false);
        contenido.add(pagina(apariencia()), categorias[0]);
        contenido.add(pagina(editor()), categorias[1]);
        contenido.add(pagina(tiempo()), categorias[2]);
        contenido.add(pagina(atajos()), categorias[3]);
        contenido.add(pagina(acerca()), categorias[4]);
        p.add(contenido, BorderLayout.CENTER);
        lista.setSelectedIndex(0);
        return p;
    }

    private static JScrollPane pagina(JPanel interior) {
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        arriba.add(interior, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(arriba);
        s.setBorder(null);
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(16);
        return s;
    }

    private static JPanel columna() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static JLabel titulo(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(TemaInterfaz.fuenteMarca(16));
        l.setForeground(TemaInterfaz.ACENTO);
        l.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        l.setBorder(BorderFactory.createEmptyBorder(14, 0, 8, 0));
        return l;
    }

    private static JLabel ayuda(String texto) {
        JLabel l = new JLabel("<html><body style='width:480px'>" + texto + "</body></html>");
        l.setForeground(TemaInterfaz.TENUE);
        l.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        return l;
    }

    private static JCheckBox casilla(String texto, boolean activa, java.util.function.Consumer<Boolean> alCambiar) {
        JCheckBox c = new JCheckBox(texto, activa);
        c.setOpaque(false);
        c.setForeground(TemaInterfaz.TEXTO);
        c.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        c.addActionListener(e -> alCambiar.accept(c.isSelected()));
        return c;
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton b = new JButton(texto);
        b.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        b.addActionListener(e -> accion.run());
        return b;
    }

    // ---------------------------------------------------------------- páginas

    private JPanel apariencia() {
        JPanel p = columna();
        p.add(titulo("Tema"));
        p.add(ayuda("Los colores de todo Códice. Cambia al instante."));
        JPanel rejilla = new JPanel(new GridLayout(0, 3, 10, 10));
        rejilla.setOpaque(false);
        rejilla.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        for (Paleta paleta : Paleta.TODAS) {
            Tarjeta t = new Tarjeta(paleta.id().equals(host.tema()), new Dimension(170, 76), g -> pintarTema(g, paleta));
            t.alElegir(() -> {
                host.tema(paleta.id());
                temas.forEach(o -> o.elegida(o == t));
            });
            temas.add(t);
            rejilla.add(t);
        }
        p.add(rejilla);

        p.add(titulo("Tipografía"));
        p.add(ayuda("La letra del editor. Códice Script es manuscrita y es la que lleva la marca; Códice Mono es más sobria."));
        JPanel dos = new JPanel(new GridLayout(1, 2, 10, 0));
        dos.setOpaque(false);
        dos.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        for (String cual : new String[] {"script", "mono"}) {
            Tarjeta t = new Tarjeta(cual.equals(host.tipografia()), new Dimension(240, 96), g -> pintarLetra(g, cual));
            t.alElegir(() -> {
                host.tipografia(cual);
                letras.forEach(o -> o.elegida(o == t));
            });
            letras.add(t);
            dos.add(t);
        }
        p.add(dos);

        p.add(titulo("Tamaño de la letra"));
        JSlider deslizador = new JSlider(10, 32, host.fuente());
        deslizador.setOpaque(false);
        deslizador.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        deslizador.setMaximumSize(new Dimension(420, 40));
        deslizador.addChangeListener(e -> {
            host.fuente(deslizador.getValue());
            muestraTamano.setText(deslizador.getValue() + " pt   —   crearUsuario(nombre) => ok");
            muestraTamano.setFont(TemaInterfaz.fuenteEditor(deslizador.getValue()));
        });
        muestraTamano.setForeground(TemaInterfaz.TEXTO);
        muestraTamano.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        muestraTamano.setText(host.fuente() + " pt   —   crearUsuario(nombre) => ok");
        muestraTamano.setFont(TemaInterfaz.fuenteEditor(host.fuente()));
        p.add(deslizador);
        p.add(Box.createVerticalStrut(6));
        p.add(muestraTamano);

        p.add(titulo("Botones de la barra"));
        p.add(ayuda("La forma de los íconos de la izquierda."));
        ButtonGroup grupo = new ButtonGroup();
        for (String[] estilo : new String[][] {{"burbujas", "Burbujas: círculos que se vuelven cuadrados redondeados"},
                {"sellos", "Sellos: medallones con borde de lacre"}, {"separadores", "Separadores: pestañas de cuaderno"},
                {"clasico", "Clásico: solo el ícono"}}) {
            JRadioButton r = new JRadioButton(estilo[1], estilo[0].equals(host.estiloBarra()));
            r.setOpaque(false);
            r.setForeground(TemaInterfaz.TEXTO);
            r.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            r.addActionListener(e -> host.estiloBarra(estilo[0]));
            grupo.add(r);
            p.add(r);
        }

        p.add(titulo("Pantalla"));
        p.add(casilla("Franja de pulso arriba (pomodoro, horas de hoy y próxima entrega)", host.franja(), host::franja));
        p.add(casilla("Mapa del código a la derecha del editor", host.mapa(), host::mapa));
        return p;
    }

    private JPanel editor() {
        JPanel p = columna();
        p.add(titulo("Escribir"));
        p.add(casilla("Autocompletado mientras escribes", host.autocompletar(), host::autocompletar));
        p.add(ayuda("Sugiere palabras, fragmentos, etiquetas HTML, propiedades CSS y métodos. Con Tab expandes abreviaturas Emmet."));
        p.add(titulo("Sugerencias"));
        ButtonGroup grupo = new ButtonGroup();
        JRadioButton local = new JRadioButton("Códice (en tu equipo, sin enviar nada)", !host.modoIa());
        JRadioButton ia = new JRadioButton("IA (envía el texto cercano al cursor a xAI)", host.modoIa());
        for (JRadioButton r : new JRadioButton[] {local, ia}) {
            r.setOpaque(false);
            r.setForeground(TemaInterfaz.TEXTO);
            r.setAlignmentX(JComponent.LEFT_ALIGNMENT);
            grupo.add(r);
            p.add(r);
        }
        local.addActionListener(e -> host.modoIa(false));
        ia.addActionListener(e -> host.modoIa(true));
        p.add(Box.createVerticalStrut(6));
        p.add(boton("Clave de la IA…", host::pedirClaveIa));
        p.add(titulo("Aprendizaje"));
        p.add(casilla("Aprender de mi código (un motor local, en este equipo)", host.aprender(), host::aprender));
        p.add(ayuda("Lo que aprende nunca sale de tu computador."));
        return p;
    }

    private JPanel tiempo() {
        JPanel p = columna();
        p.add(titulo("Tiempo"));
        p.add(ayuda("Pomodoro, notas con entrega, horas por proyecto y tu tarifa (CLP, USD o EUR) se configuran en su propia ventana."));
        p.add(boton("Abrir Tiempo…", host::abrirTiempo));
        return p;
    }

    private JPanel atajos() {
        JPanel p = columna();
        p.add(titulo("Atajos y comandos propios"));
        p.add(ayuda("Cambia cualquier atajo y crea comandos que corren en la consola, en la carpeta de tu proyecto."));
        p.add(boton("Abrir atajos…", host::abrirAtajos));
        return p;
    }

    private JPanel acerca() {
        JPanel p = columna();
        JLabel marca = new JLabel("códice");
        marca.setFont(TemaInterfaz.fuenteMarca(34));
        marca.setForeground(TemaInterfaz.TEXTO);
        marca.setAlignmentX(JComponent.LEFT_ALIGNMENT);
        p.add(marca);
        p.add(ayuda("Un editor hecho por una persona, con tiempo y cariño. Funciona en macOS, Windows y Linux."));
        p.add(titulo("Tipografías"));
        p.add(ayuda("Códice Mono y Códice Script son versiones modificadas de Victor Mono (Rune Bjørnerås), "
                + "bajo la licencia SIL Open Font License 1.1."));
        if (host.hayApoyo()) {
            p.add(titulo("Apoyar"));
            p.add(ayuda("Es voluntario: nada se bloquea si no lo haces."));
            p.add(boton("♥  Apoyar a Códice…", host::abrirApoyo));
        }
        return p;
    }

    // ---------------------------------------------------------------- muestras

    private static void pintarTema(Graphics2D g, Paleta p) {
        g.setColor(p.editor());
        g.fillRect(0, 0, 170, 76);
        g.setColor(p.fondo());
        g.fillRect(0, 0, 26, 76);
        g.setColor(p.acento());
        g.fillRoundRect(6, 8, 14, 14, 8, 8);
        g.setColor(p.tenue());
        g.fillRoundRect(6, 30, 14, 14, 8, 8);
        g.fillRoundRect(6, 50, 14, 14, 8, 8);
        g.setColor(p.clave());
        g.fillRoundRect(36, 10, 38, 6, 3, 3);
        g.setColor(p.cadena());
        g.fillRoundRect(78, 10, 30, 6, 3, 3);
        g.setColor(p.funcion());
        g.fillRoundRect(36, 24, 26, 6, 3, 3);
        g.setColor(p.texto());
        g.fillRoundRect(66, 24, 40, 6, 3, 3);
        g.setColor(p.comentario());
        g.fillRoundRect(36, 38, 70, 6, 3, 3);
        g.setColor(p.numero());
        g.fillRoundRect(36, 52, 18, 6, 3, 3);
        g.setColor(p.texto());
        g.setFont(g.getFont().deriveFont(Font.BOLD, 11f));
        // Solo el nombre corto: «Letrero (neón de Códice)» → «Letrero».
        String nombre = p.nombre();
        int parentesis = nombre.indexOf(" (");
        g.drawString(parentesis > 0 ? nombre.substring(0, parentesis) : nombre, 36, 71);
    }

    private static void pintarLetra(Graphics2D g, String cual) {
        g.setColor(TemaInterfaz.EDITOR);
        g.fillRect(0, 0, 240, 96);
        g.setColor(TemaInterfaz.ACENTO);
        g.setFont(g.getFont().deriveFont(Font.BOLD, 12f));
        g.drawString("script".equals(cual) ? "Códice Script" : "Códice Mono", 12, 20);
        g.setColor(TemaInterfaz.TEXTO);
        g.setFont(TemaInterfaz.fuenteDe(cual, 15));
        g.drawString("function crear(nombre) {", 12, 46);
        g.drawString("  return nombre !== null;", 12, 68);
        g.drawString("}", 12, 88);
    }

    /** Una tarjeta redonda con una muestra dibujada; la elegida lleva un borde naranja. */
    private static final class Tarjeta extends JPanel {
        private final java.util.function.Consumer<Graphics2D> muestra;
        private boolean elegida;
        private boolean encima;
        private Runnable alElegir = () -> { };

        Tarjeta(boolean elegida, Dimension tamano, java.util.function.Consumer<Graphics2D> muestra) {
            this.elegida = elegida;
            this.muestra = muestra;
            setOpaque(false);
            setPreferredSize(tamano);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    encima = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    encima = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    alElegir.run();
                }
            });
        }

        void alElegir(Runnable accion) {
            alElegir = accion;
        }

        void elegida(boolean valor) {
            elegida = valor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                RoundRectangle2D forma = new RoundRectangle2D.Double(2, 2, getWidth() - 4, getHeight() - 4, 18, 18);
                Graphics2D interior = (Graphics2D) g.create();
                interior.setClip(forma);
                interior.translate(2, 2);
                muestra.accept(interior);
                interior.dispose();
                g.setStroke(new java.awt.BasicStroke(elegida ? 3f : 1.5f));
                g.setColor(elegida ? TemaInterfaz.ACENTO : encima ? TemaInterfaz.TEXTO : TemaInterfaz.LINEA);
                g.draw(forma);
            } finally {
                g.dispose();
            }
        }
    }
}
