package codice.ui;

import codice.comun.Html;
import codice.TemaInterfaz;
import codice.desafios.Catalogo;
import codice.desafios.Desafio;
import codice.desafios.Desafio.Lenguaje;
import codice.desafios.Progreso;
import codice.desafios.Verificador;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;

/**
 * Desafíos: retos de programación por nivel. Se resuelven en el editor, en Python o JavaScript, y se verifican
 * en este equipo contra sus casos de prueba. Cada desafío resuelto suma a la racha de días.
 */
final class VentanaDesafios {
    interface Anfitrion {
        void abrir(Path archivo);

        /** Si ese archivo está abierto y con cambios, lo guarda antes de verificar. */
        void guardarSiEstaAbierto(Path archivo);
    }

    private static VentanaDesafios abierta;

    private final Anfitrion host;
    private final Progreso progreso;
    private final Path carpeta = Path.of(System.getProperty("user.home"), "Códice", "desafios");
    private final JFrame frame = new JFrame("Desafíos");
    private final DefaultListModel<Desafio> modelo = new DefaultListModel<>();
    private final JList<Desafio> lista = new JList<>(modelo);
    private final JLabel cuenta = new JLabel(" ");
    private final JLabel titulo = new JLabel(" ");
    private final JLabel meta = new JLabel(" ");
    private final JLabel enunciado = new JLabel(" ");
    private final JLabel ejemplos = new JLabel(" ");
    private final JLabel pista = new JLabel(" ");
    private final JLabel resultado = new JLabel(" ");
    private final JComboBox<Lenguaje> lenguaje = new JComboBox<>(Lenguaje.values());
    private final JButton abrir = new JButton("Abrir en el editor");
    private final JButton verificar = new JButton("Verificar");
    private final JButton verPista = new JButton("Ver pista");

    private VentanaDesafios(Frame padre, Anfitrion host, Progreso progreso) {
        this.host = host;
        this.progreso = progreso;
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(1000, 660);
        frame.setMinimumSize(new Dimension(780, 500));
        frame.setLocationRelativeTo(padre);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                abierta = null;
            }
        });
        Catalogo.TODOS.forEach(modelo::addElement);
        int primero = 0;
        for (int i = 0; i < modelo.size(); i++) {
            if (!progreso.resuelto(modelo.get(i).id())) {
                primero = i;
                break;
            }
        }
        lista.setSelectedIndex(primero);
        refrescarCuenta();
    }

    static void mostrar(Frame padre, Anfitrion host, Progreso progreso) {
        if (abierta == null) {
            abierta = new VentanaDesafios(padre, host, progreso);
        }
        abierta.frame.setVisible(true);
        abierta.frame.toFront();
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(TemaInterfaz.FONDO);

        JPanel izquierda = new JPanel(new BorderLayout(0, 10));
        izquierda.setBackground(TemaInterfaz.FONDO);
        izquierda.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(14, 12, 12, 12)));
        izquierda.setPreferredSize(new Dimension(290, 0));
        JLabel nombre = new JLabel("Desafíos");
        nombre.setFont(TemaInterfaz.fuenteMarca(20));
        nombre.setForeground(TemaInterfaz.ACENTO);
        cuenta.setForeground(TemaInterfaz.TENUE);
        JPanel cabecera = new JPanel(new BorderLayout(0, 4));
        cabecera.setOpaque(false);
        cabecera.add(nombre, BorderLayout.NORTH);
        cabecera.add(cuenta, BorderLayout.SOUTH);
        izquierda.add(cabecera, BorderLayout.NORTH);
        lista.setBackground(TemaInterfaz.FONDO);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setFixedCellHeight(48);
        lista.setCellRenderer(new Fila());
        lista.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && lista.getSelectedValue() != null) {
                mostrarDesafio(lista.getSelectedValue());
            }
        });
        JScrollPane desplazamiento = new JScrollPane(lista);
        desplazamiento.setBorder(null);
        desplazamiento.getViewport().setBackground(TemaInterfaz.FONDO);
        izquierda.add(desplazamiento, BorderLayout.CENTER);
        raiz.add(izquierda, BorderLayout.WEST);

        JPanel derecha = new JPanel();
        derecha.setLayout(new javax.swing.BoxLayout(derecha, javax.swing.BoxLayout.Y_AXIS));
        derecha.setBackground(TemaInterfaz.EDITOR);
        derecha.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        titulo.setFont(TemaInterfaz.fuenteMarca(24));
        titulo.setForeground(TemaInterfaz.TEXTO);
        meta.setForeground(TemaInterfaz.ACENTO);
        enunciado.setForeground(TemaInterfaz.TEXTO);
        enunciado.setFont(enunciado.getFont().deriveFont(14f));
        ejemplos.setForeground(TemaInterfaz.TEXTO);
        pista.setForeground(TemaInterfaz.TENUE);
        resultado.setForeground(TemaInterfaz.TEXTO);
        for (JLabel l : new JLabel[] {titulo, meta, enunciado, ejemplos, pista, resultado}) {
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
        }
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        botones.setOpaque(false);
        botones.setAlignmentX(Component.LEFT_ALIGNMENT);
        botones.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        lenguaje.setRenderer((l, valor, i, sel, foco) -> {
            JLabel e = new JLabel(valor == null ? "" : "  " + valor.nombre);
            e.setOpaque(true);
            e.setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.ELEVADO);
            e.setForeground(TemaInterfaz.TEXTO);
            return e;
        });
        lenguaje.addActionListener(e -> {
            if (lista.getSelectedValue() != null) {
                mostrarDesafio(lista.getSelectedValue());
            }
        });
        abrir.addActionListener(e -> abrirEnEditor());
        verificar.addActionListener(e -> verificar());
        verPista.addActionListener(e -> {
            Desafio d = lista.getSelectedValue();
            if (d != null) {
                pista.setText(html("💡 " + d.pista()));
            }
        });
        botones.add(lenguaje);
        botones.add(abrir);
        botones.add(verificar);
        botones.add(verPista);
        derecha.add(titulo);
        derecha.add(javax.swing.Box.createVerticalStrut(4));
        derecha.add(meta);
        derecha.add(javax.swing.Box.createVerticalStrut(14));
        derecha.add(enunciado);
        derecha.add(javax.swing.Box.createVerticalStrut(14));
        derecha.add(ejemplos);
        derecha.add(javax.swing.Box.createVerticalStrut(16));
        derecha.add(botones);
        derecha.add(javax.swing.Box.createVerticalStrut(10));
        derecha.add(pista);
        derecha.add(javax.swing.Box.createVerticalStrut(10));
        derecha.add(resultado);
        JScrollPane desplazamientoDerecha = new JScrollPane(derecha);
        desplazamientoDerecha.setBorder(null);
        desplazamientoDerecha.getVerticalScrollBar().setUnitIncrement(16);
        desplazamientoDerecha.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        raiz.add(desplazamientoDerecha, BorderLayout.CENTER);
        return raiz;
    }

    private static String html(String texto) {
        return "<html><body style='width:560px'>" + texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\n", "<br>") + "</body></html>";
    }

    private void mostrarDesafio(Desafio d) {
        titulo.setText(d.titulo() + (progreso.resuelto(d.id()) ? "  ✓" : ""));
        meta.setText(d.nivel().nombre + "  ·  " + d.tema());
        enunciado.setText(html(d.enunciado()));
        Lenguaje l = (Lenguaje) lenguaje.getSelectedItem();
        String funcion = l == Lenguaje.PYTHON ? d.funcionPy() : d.funcionJs();
        StringBuilder sb = new StringBuilder("<html><body style='width:560px'><b>Ejemplos</b><br><span style='font-family:monospace'>");
        for (Desafio.Caso c : d.casos().subList(0, Math.min(2, d.casos().size()))) {
            String args = c.argumentos().strip();
            args = args.substring(1, args.length() - 1);
            sb.append(Html.escapar(funcion + "(" + args + ")")).append(" → ").append(Html.escapar(c.esperado())).append("<br>");
        }
        ejemplos.setText(sb.append("</span></body></html>").toString());
        pista.setText(" ");
        resultado.setText(" ");
    }


    private Path archivo(Desafio d, Lenguaje l) {
        return carpeta.resolve(d.id() + l.extension);
    }

    private void abrirEnEditor() {
        Desafio d = lista.getSelectedValue();
        Lenguaje l = (Lenguaje) lenguaje.getSelectedItem();
        if (d == null || l == null) {
            return;
        }
        Path ruta = archivo(d, l);
        try {
            if (!Files.exists(ruta)) {
                Files.createDirectories(carpeta);
                Files.writeString(ruta, d.inicio(l), StandardCharsets.UTF_8);
            }
            host.abrir(ruta);
            resultado.setText(html("Escribe tu solución en " + ruta.getFileName() + ", guarda y pulsa Verificar."));
        } catch (IOException e) {
            resultado.setText(html("No pude crear el archivo: " + e.getMessage()));
        }
    }

    private void verificar() {
        Desafio d = lista.getSelectedValue();
        Lenguaje l = (Lenguaje) lenguaje.getSelectedItem();
        if (d == null || l == null) {
            return;
        }
        Path ruta = archivo(d, l);
        if (!Files.exists(ruta)) {
            resultado.setText(html("Primero ábrelo en el editor y escribe tu solución."));
            return;
        }
        host.guardarSiEstaAbierto(ruta);
        verificar.setEnabled(false);
        resultado.setForeground(TemaInterfaz.TENUE);
        resultado.setText("Verificando…");
        new SwingWorker<Verificador.Resultado, Void>() {
            @Override
            protected Verificador.Resultado doInBackground() throws IOException {
                return Verificador.verificar(d, l, Files.readString(ruta, StandardCharsets.UTF_8), Duration.ofSeconds(8));
            }

            @Override
            protected void done() {
                verificar.setEnabled(true);
                try {
                    mostrarResultado(d, l, get());
                } catch (Exception e) {
                    resultado.setText(html("No se pudo verificar: " + e.getMessage()));
                }
            }
        }.execute();
    }

    private void mostrarResultado(Desafio d, Lenguaje l, Verificador.Resultado r) {
        String funcion = l == Lenguaje.PYTHON ? d.funcionPy() : d.funcionJs();
        StringBuilder sb = new StringBuilder("<html><body style='width:560px'>");
        if (!r.error().isEmpty()) {
            resultado.setForeground(TemaInterfaz.PELIGRO);
            sb.append("<b>No se pudo correr tu código</b><br><span style='font-family:monospace'>")
                    .append(Html.escapar(r.error()).replace("\n", "<br>")).append("</span>");
        } else {
            boolean todo = r.todoBien();
            resultado.setForeground(TemaInterfaz.TEXTO);
            sb.append("<b style='color:").append(todo ? "#8FBF8A" : "#E3896C").append("'>")
                    .append(todo ? "¡Resuelto! Pasaste los " + r.total() + " casos." : r.pasados() + " de " + r.total() + " casos")
                    .append("</b><br><br><span style='font-family:monospace'>");
            for (Verificador.CasoResultado c : r.casos()) {
                Desafio.Caso caso = d.casos().get(Math.min(c.indice(), d.casos().size() - 1));
                String args = caso.argumentos().strip();
                args = args.substring(1, args.length() - 1);
                sb.append(c.ok() ? "<span style='color:#8FBF8A'>✓</span> " : "<span style='color:#E3896C'>✗</span> ")
                        .append(Html.escapar(funcion + "(" + args + ")"));
                if (!c.ok()) {
                    sb.append("<br>&nbsp;&nbsp;&nbsp;esperaba ").append(Html.escapar(caso.esperado()))
                            .append(c.error().isEmpty() ? ", obtuviste " + Html.escapar(c.obtenido()) : ", error: " + Html.escapar(c.error()));
                }
                sb.append("<br>");
            }
            sb.append("</span>");
            if (todo) {
                boolean nuevo = !progreso.resuelto(d.id());
                progreso.marcar(d.id(), l.nombre, LocalDate.now());
                if (nuevo) {
                    sb.append("<br>Racha: ").append(progreso.racha(LocalDate.now())).append(" día(s) seguidos. ¡Sigue así!");
                }
                refrescarCuenta();
                lista.repaint();
                titulo.setText(d.titulo() + "  ✓");
            }
        }
        resultado.setText(sb.append("</body></html>").toString());
    }

    private void refrescarCuenta() {
        int racha = progreso.racha(LocalDate.now());
        cuenta.setText(progreso.cantidad() + " de " + Catalogo.TODOS.size() + " resueltos" + (racha > 0 ? "  ·  racha " + racha + " 🔥" : ""));
    }

    /** Cada desafío con su nivel en color y una marca si ya está resuelto. */
    private final class Fila extends JPanel implements ListCellRenderer<Desafio> {
        private final JLabel nombre = new JLabel();
        private final JLabel nivel = new JLabel();

        Fila() {
            super(new BorderLayout(0, 2));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 13f));
            nivel.setFont(nivel.getFont().deriveFont(11f));
            add(nombre, BorderLayout.NORTH);
            add(nivel, BorderLayout.SOUTH);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Desafio> l, Desafio d, int i, boolean sel, boolean foco) {
            boolean hecho = progreso.resuelto(d.id());
            nombre.setText((hecho ? "✓  " : "") + d.titulo());
            nombre.setForeground(hecho ? TemaInterfaz.EXITO : TemaInterfaz.TEXTO);
            nivel.setText(d.nivel().nombre + " · " + d.tema());
            nivel.setForeground(switch (d.nivel()) {
                case BASICO -> TemaInterfaz.EXITO;
                case INTERMEDIO -> TemaInterfaz.AVISO;
                case AVANZADO -> TemaInterfaz.PELIGRO;
                case EXPERTO -> new Color(0xC9A6E0);
            });
            setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
            return this;
        }
    }
}
