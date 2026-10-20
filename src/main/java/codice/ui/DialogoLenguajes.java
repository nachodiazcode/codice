package codice.ui;

import codice.TemaInterfaz;
import codice.comun.Html;
import codice.editor.Inicios;
import codice.editor.NuevoProyecto;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * «¿Con qué lenguaje quieres programar hoy?»: el catálogo de lenguajes y frameworks, como el «Nuevo
 * proyecto» de IntelliJ. Cada tarjeta trae su ícono, un lema y un primer programa listo para correr.
 */
final class DialogoLenguajes {
    /** Lo elegido: el lenguaje, el nombre del proyecto y dónde crearlo. */
    record Eleccion(Inicios.Inicio inicio, String nombre, Path padre) {
    }

    private final JDialog dialogo;
    private final JPanel grilla = new Grilla();
    private final JTextField buscar = new JTextField(18);
    private final JTextField nombre = new JTextField(18);
    private final JLabel donde = new JLabel();
    private final JLabel detalle = new JLabel(" ");
    private final JLabel aviso = new JLabel(" ");
    private final JButton crear = new JButton("Crear proyecto  ✦");
    private final List<Tarjeta> tarjetas = new ArrayList<>();
    private String categoria = "Populares";
    private Inicios.Inicio elegido;
    private Path padre = NuevoProyecto.carpetaPorDefecto();
    private Eleccion resultado;

    private DialogoLenguajes(Frame padreVentana) {
        dialogo = new JDialog(padreVentana, "Elige tu lenguaje", true);
        dialogo.setContentPane(armar());
        dialogo.setSize(1000, 700);
        dialogo.setMinimumSize(new Dimension(760, 560));
        dialogo.setLocationRelativeTo(padreVentana);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.getRootPane().setDefaultButton(crear);
        llenar();
    }

    /** Muestra el catálogo y devuelve lo elegido, o null si se cerró. */
    static Eleccion elegir(Frame padre) {
        DialogoLenguajes d = new DialogoLenguajes(padre);
        javax.swing.SwingUtilities.invokeLater(d.buscar::requestFocusInWindow);
        d.dialogo.setVisible(true);
        return d.resultado;
    }

    private JPanel armar() {
        JPanel raiz = new JPanel(new BorderLayout(0, 16));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));

        JLabel titulo = new JLabel("¿Con qué lenguaje quieres programar hoy?");
        titulo.setFont(TemaInterfaz.fuenteMarca(26));
        titulo.setForeground(TemaInterfaz.TEXTO);
        JLabel sub = new JLabel(Inicios.todos().size() + " lenguajes y frameworks, cada uno con un primer programa "
                + "listo para correr.");
        sub.setForeground(TemaInterfaz.TENUE);
        buscar.putClientProperty("JTextField.placeholderText", "Buscar: kotlin, cobol, móvil…");
        buscar.putClientProperty("JTextField.showClearButton", true);
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                llenar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                llenar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                llenar();
            }
        });
        JPanel textos = new JPanel(new GridLayout(2, 1, 0, 4));
        textos.setOpaque(false);
        textos.add(titulo);
        textos.add(sub);
        JPanel cabeza = new JPanel(new BorderLayout(16, 0));
        cabeza.setOpaque(false);
        cabeza.add(textos, BorderLayout.CENTER);
        JPanel caja = new JPanel(new BorderLayout());
        caja.setOpaque(false);
        caja.add(buscar, BorderLayout.SOUTH);
        cabeza.add(caja, BorderLayout.EAST);

        JPanel fichas = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fichas.setOpaque(false);
        ButtonGroup grupo = new ButtonGroup();
        List<String> categorias = new ArrayList<>();
        categorias.add("Todos");
        categorias.addAll(Inicios.CATEGORIAS);
        for (String c : categorias) {
            JToggleButton b = new JToggleButton(c, c.equals(categoria));
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusable(false);
            b.addActionListener(e -> {
                categoria = c;
                llenar();
            });
            grupo.add(b);
            fichas.add(b);
        }
        JPanel norte = new JPanel(new BorderLayout(0, 16));
        norte.setOpaque(false);
        norte.add(cabeza, BorderLayout.NORTH);
        norte.add(fichas, BorderLayout.SOUTH);
        raiz.add(norte, BorderLayout.NORTH);

        grilla.setOpaque(false);
        grilla.setLayout(new GridLayout(0, 4, 12, 12));
        JScrollPane scroll = new JScrollPane(grilla);
        scroll.setBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        raiz.add(scroll, BorderLayout.CENTER);

        // Pie: nombre, carpeta y crear.
        nombre.putClientProperty("JTextField.placeholderText", "nombre-del-proyecto");
        donde.setForeground(TemaInterfaz.TENUE);
        donde.setText("en " + padre);
        JButton cambiar = new JButton("Cambiar…");
        cambiar.addActionListener(e -> {
            Path p = Selectores.carpeta((Frame) dialogo.getOwner(), padre);
            if (p != null) {
                padre = p;
                donde.setText("en " + padre);
            }
        });
        crear.putClientProperty("JButton.buttonType", "roundRect");
        crear.setFont(crear.getFont().deriveFont(Font.BOLD, 14f));
        crear.setEnabled(false);
        crear.addActionListener(e -> confirmar());
        detalle.setForeground(TemaInterfaz.TENUE);
        detalle.setFont(detalle.getFont().deriveFont(12f));
        aviso.setForeground(TemaInterfaz.PELIGRO);
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fila.setOpaque(false);
        JLabel etiqueta = new JLabel("Proyecto");
        etiqueta.setForeground(TemaInterfaz.TEXTO);
        fila.add(etiqueta);
        fila.add(nombre);
        fila.add(donde);
        fila.add(cambiar);
        JPanel izquierda = new JPanel(new GridLayout(3, 1, 0, 2));
        izquierda.setOpaque(false);
        izquierda.add(fila);
        izquierda.add(detalle);
        izquierda.add(aviso);
        JPanel pie = new JPanel(new BorderLayout(12, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(14, 0, 0, 0)));
        pie.add(izquierda, BorderLayout.CENTER);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 18));
        derecha.setOpaque(false);
        derecha.add(crear);
        pie.add(derecha, BorderLayout.EAST);
        raiz.add(pie, BorderLayout.SOUTH);
        return raiz;
    }

    private void llenar() {
        grilla.removeAll();
        tarjetas.clear();
        List<Inicios.Inicio> lista = Inicios.filtrar(buscar.getText().isBlank() ? categoria : "Todos", buscar.getText());
        for (Inicios.Inicio i : lista) {
            Tarjeta t = new Tarjeta(i);
            tarjetas.add(t);
            grilla.add(t);
        }
        if (lista.isEmpty()) {
            JLabel nada = new JLabel("Nada con ese nombre todavía. Prueba con otra palabra.", SwingConstants.CENTER);
            nada.setForeground(TemaInterfaz.TENUE);
            grilla.add(nada);
        }
        grilla.revalidate();
        grilla.repaint();
    }

    private void elegir(Inicios.Inicio i) {
        boolean nombreAutomatico = nombre.getText().isBlank()
                || (elegido != null && nombre.getText().equals(nombreSugerido(elegido)));
        elegido = i;
        if (nombreAutomatico) {
            nombre.setText(nombreSugerido(i));
        }
        detalle.setText("<html>" + Html.escapar(i.nombre()) + " · Para ejecutarlo: <b>" + Html.escapar(i.ejecutar())
                + "</b> · Necesitas: " + Html.escapar(i.necesitas()) + "</html>");
        aviso.setText(" ");
        crear.setEnabled(true);
        tarjetas.forEach(Tarjeta::repaint);
    }

    private String nombreSugerido(Inicios.Inicio i) {
        return NuevoProyecto.nombreLibre(padre, "hola-" + i.id());
    }

    private void confirmar() {
        if (elegido == null) {
            return;
        }
        String motivo = NuevoProyecto.problema(padre, nombre.getText());
        if (motivo != null) {
            aviso.setText(motivo);
            return;
        }
        resultado = new Eleccion(elegido, nombre.getText().strip(), padre);
        dialogo.dispose();
    }

    /** Elige el color del texto sobre el ícono: oscuro sobre colores claros (como el amarillo de JavaScript). */
    static Color textoSobre(Color fondo) {
        double luz = (0.299 * fondo.getRed() + 0.587 * fondo.getGreen() + 0.114 * fondo.getBlue()) / 255;
        return luz > 0.62 ? new Color(0x1B1B1F) : Color.WHITE;
    }

    /** Una tarjeta del catálogo: ícono con la sigla, nombre y lema. */
    private final class Tarjeta extends JPanel {
        private final Inicios.Inicio inicio;
        private boolean encima;

        Tarjeta(Inicios.Inicio inicio) {
            this.inicio = inicio;
            setOpaque(false);
            setPreferredSize(new Dimension(210, 112));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(inicio.nombre() + " · " + inicio.lema());
            getAccessibleContext().setAccessibleName(inicio.nombre());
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
                    elegir(inicio);
                    if (e.getClickCount() == 2) {
                        confirmar();
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            boolean marcado = inicio == elegido;
            int w = getWidth();
            int h = getHeight();
            Color c1 = new Color(inicio.color());
            Color c2 = new Color(inicio.color2());
            RoundRectangle2D caja = new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 18, 18);
            g2.setColor(encima || marcado ? TemaInterfaz.MARCA : TemaInterfaz.ELEVADO);
            g2.fill(caja);
            if (encima || marcado) {
                // Un brillo del color del lenguaje.
                g2.setPaint(new GradientPaint(0, 0, new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 55), w, h,
                        new Color(c1.getRed(), c1.getGreen(), c1.getBlue(), 0)));
                g2.fill(caja);
            }
            g2.setStroke(new BasicStroke(marcado ? 2f : 1f));
            g2.setColor(marcado ? TemaInterfaz.ACENTO : TemaInterfaz.LINEA);
            g2.draw(caja);

            // Ícono: la sigla sobre los colores del lenguaje.
            int lado = 48;
            int x = 16;
            int y = 16;
            RoundRectangle2D icono = new RoundRectangle2D.Float(x, y, lado, lado, 14, 14);
            g2.setPaint(new GradientPaint(x, y, c1, x + lado, y + lado, c2));
            g2.fill(icono);
            g2.setColor(new Color(255, 255, 255, 50));
            g2.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, lado - 1, lado - 1, 14, 14));
            String sigla = inicio.sigla();
            float tam = sigla.length() <= 1 ? 26f : sigla.length() == 2 ? 21f : 15f;
            g2.setFont(TemaInterfaz.fuenteMarca(Math.round(tam)));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(textoSobre(c1));
            g2.drawString(sigla, x + (lado - fm.stringWidth(sigla)) / 2f, y + (lado + fm.getAscent() - fm.getDescent()) / 2f);

            // Nombre y categoría.
            g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
            g2.setColor(TemaInterfaz.TEXTO);
            g2.drawString(inicio.nombre(), x + lado + 12, y + 20);
            g2.setFont(getFont().deriveFont(11f));
            g2.setColor(TemaInterfaz.TENUE);
            g2.drawString(inicio.categoria(), x + lado + 12, y + 38);

            // Lema en dos líneas como máximo.
            g2.setFont(getFont().deriveFont(12.5f));
            g2.setColor(TemaInterfaz.TENUE);
            fm = g2.getFontMetrics();
            int ancho = w - 2 * x;
            int ly = y + lado + 22;
            StringBuilder linea = new StringBuilder();
            int lineas = 0;
            for (String palabra : inicio.lema().split(" ")) {
                String prueba = linea.isEmpty() ? palabra : linea + " " + palabra;
                if (fm.stringWidth(prueba) > ancho && !linea.isEmpty()) {
                    g2.drawString(linea.toString(), x, ly);
                    ly += fm.getHeight();
                    linea = new StringBuilder(palabra);
                    if (++lineas == 2) {
                        break;
                    }
                } else {
                    linea = new StringBuilder(prueba);
                }
            }
            if (lineas < 2 && !linea.isEmpty()) {
                g2.drawString(linea.toString(), x, ly);
            }
            g2.dispose();
        }
    }

    /** La grilla se estira a lo ancho del scroll para que las columnas se repartan bien. */
    private static final class Grilla extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
            return r.height - 40;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
