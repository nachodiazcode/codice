package codice.ui;

import codice.TemaInterfaz;
import codice.arquitectura.Detector;
import codice.arquitectura.Detector.Hallazgo;
import codice.arquitectura.Detector.Informe;
import codice.arquitectura.Patron;
import codice.comun.Html;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;

/**
 * «Arquitectura»: qué estilo tiene el proyecto, qué patrones de diseño usa (con ejemplos reales que se
 * abren con un doble clic) y qué anti-patrones conviene atender. A la izquierda está todo el catálogo:
 * lo que no aparece se ve tenue, pero igual se puede leer para aprender.
 */
final class VentanaArquitectura {
    interface Anfitrion {
        Path carpeta();

        List<Path> archivos();

        void abrirEn(Path ruta, int linea);
    }

    private final Anfitrion anfitrion;
    private final JFrame frame = new JFrame("Arquitectura");
    private final JLabel estilo = new JLabel("Leyendo el proyecto…");
    private final JLabel explicacion = new JLabel(" ");
    private final JLabel numeros = new JLabel(" ");
    private final DefaultListModel<Patron> modeloPatrones = new DefaultListModel<>();
    private final JList<Patron> patrones = new JList<>(modeloPatrones);
    private final JEditorPane ficha = new JEditorPane("text/html", "");
    private final DefaultListModel<Hallazgo> modeloEjemplos = new DefaultListModel<>();
    private final JList<Hallazgo> ejemplos = new JList<>(modeloEjemplos);
    private final JButton reanalizar = new JButton("Reanalizar");
    private final JButton copiar = new JButton("Copiar informe (Markdown)");
    private Informe informe;

    private VentanaArquitectura(Anfitrion anfitrion) {
        this.anfitrion = anfitrion;
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(1020, 680);
        frame.setMinimumSize(new Dimension(760, 480));
    }

    static void mostrar(Frame padre, Anfitrion anfitrion) {
        VentanaArquitectura v = new VentanaArquitectura(anfitrion);
        v.frame.setLocationRelativeTo(padre);
        v.frame.setVisible(true);
        v.analizar();
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));

        JLabel antes = new JLabel("Arquitectura del proyecto");
        antes.setForeground(TemaInterfaz.TENUE);
        estilo.setFont(TemaInterfaz.fuenteMarca(22));
        estilo.setForeground(TemaInterfaz.ACENTO);
        explicacion.setForeground(TemaInterfaz.TEXTO);
        numeros.setForeground(TemaInterfaz.TENUE);
        numeros.setFont(numeros.getFont().deriveFont(11f));
        JPanel cabeza = new JPanel();
        cabeza.setOpaque(false);
        cabeza.setLayout(new javax.swing.BoxLayout(cabeza, javax.swing.BoxLayout.Y_AXIS));
        cabeza.add(antes);
        cabeza.add(estilo);
        cabeza.add(explicacion);
        cabeza.add(numeros);
        raiz.add(cabeza, BorderLayout.NORTH);

        for (Patron p : Patron.values()) {
            modeloPatrones.addElement(p);
        }
        patrones.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        patrones.setBackground(TemaInterfaz.FONDO);
        patrones.setFixedCellHeight(30);
        patrones.setCellRenderer((lista, p, indice, marcado, foco) -> filaPatron(p, marcado));
        patrones.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarPatron();
            }
        });
        JScrollPane izquierda = new JScrollPane(patrones);
        izquierda.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        izquierda.setPreferredSize(new Dimension(270, 100));

        ficha.setEditable(false);
        ficha.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        ficha.setFont(ficha.getFont().deriveFont(13f));
        ficha.setBackground(TemaInterfaz.ELEVADO);
        ficha.setForeground(TemaInterfaz.TEXTO);
        ficha.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JScrollPane fichaScroll = new JScrollPane(ficha);
        fichaScroll.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        fichaScroll.setPreferredSize(new Dimension(100, 190));

        ejemplos.setBackground(TemaInterfaz.FONDO);
        ejemplos.setCellRenderer((lista, h, indice, marcado, foco) -> filaEjemplo(h, marcado));
        ejemplos.setToolTipText("Doble clic para abrirlo en el editor");
        ejemplos.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Hallazgo h = ejemplos.getSelectedValue();
                if (e.getClickCount() == 2 && h != null) {
                    anfitrion.abrirEn(h.ruta(), h.linea());
                }
            }
        });
        JScrollPane ejemplosScroll = new JScrollPane(ejemplos);
        ejemplosScroll.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        JLabel tituloEjemplos = new JLabel("En tu código  ·  doble clic para abrir");
        tituloEjemplos.setForeground(TemaInterfaz.TENUE);
        JPanel abajo = new JPanel(new BorderLayout(0, 6));
        abajo.setOpaque(false);
        abajo.add(tituloEjemplos, BorderLayout.NORTH);
        abajo.add(ejemplosScroll, BorderLayout.CENTER);

        JPanel derecha = new JPanel(new BorderLayout(0, 10));
        derecha.setOpaque(false);
        derecha.add(fichaScroll, BorderLayout.NORTH);
        derecha.add(abajo, BorderLayout.CENTER);

        JSplitPane division = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, izquierda, derecha);
        division.setBorder(null);
        division.setOpaque(false);
        division.setDividerSize(10);
        division.setResizeWeight(0);
        raiz.add(division, BorderLayout.CENTER);

        reanalizar.addActionListener(e -> analizar());
        copiar.addActionListener(e -> {
            if (informe != null) {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(informe.aMarkdown(anfitrion.carpeta())), null);
                copiar.setText("Copiado ✓");
            }
        });
        JLabel nota = new JLabel("Heurísticas sobre el texto: sirven para conversar del diseño, no para dictar sentencia.");
        nota.setForeground(TemaInterfaz.TENUE);
        nota.setFont(nota.getFont().deriveFont(11f));
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.setOpaque(false);
        botones.add(copiar);
        botones.add(reanalizar);
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.add(nota, BorderLayout.WEST);
        pie.add(botones, BorderLayout.EAST);
        raiz.add(pie, BorderLayout.SOUTH);
        return raiz;
    }

    private void analizar() {
        Path carpeta = anfitrion.carpeta();
        if (carpeta == null) {
            estilo.setText("Abre una carpeta");
            explicacion.setText("Arquitectura lee el proyecto abierto.");
            return;
        }
        List<Path> archivos = anfitrion.archivos();
        reanalizar.setEnabled(false);
        copiar.setEnabled(false);
        estilo.setText("Leyendo el proyecto…");
        new SwingWorker<Informe, Void>() {
            @Override
            protected Informe doInBackground() {
                return Detector.analizar(archivos, carpeta);
            }

            @Override
            protected void done() {
                reanalizar.setEnabled(true);
                try {
                    mostrar(get());
                } catch (Exception e) {
                    estilo.setText("No pude leer el proyecto");
                    explicacion.setText(String.valueOf(e.getMessage()));
                }
            }
        }.execute();
    }

    void mostrar(Informe nuevo) {
        informe = nuevo;
        copiar.setEnabled(true);
        copiar.setText("Copiar informe (Markdown)");
        estilo.setText(nuevo.estilo().nombre());
        explicacion.setText("<html><div style='width:820px'>" + Html.escapar(nuevo.estilo().explicacion())
                + "</div></html>");
        Map<Patron, List<Hallazgo>> grupos = nuevo.porPatron();
        long patronesUsados = grupos.keySet().stream().filter(p -> !p.antipatron()).count();
        long alertas = grupos.keySet().stream().filter(Patron::antipatron).count();
        numeros.setText(nuevo.archivos() + " archivos · " + nuevo.tipos() + " tipos · " + patronesUsados
                + " patrones en uso · " + alertas + (alertas == 1 ? " anti-patrón" : " anti-patrones")
                + (nuevo.estilo().senales().isEmpty() ? "" : " · carpetas: " + String.join(", ", nuevo.estilo().senales())));
        // Primero lo que está en el proyecto, después el resto del catálogo.
        modeloPatrones.clear();
        for (Patron p : Patron.values()) {
            if (grupos.containsKey(p) && p.antipatron()) {
                modeloPatrones.addElement(p);
            }
        }
        for (Patron p : Patron.values()) {
            if (grupos.containsKey(p) && !p.antipatron()) {
                modeloPatrones.addElement(p);
            }
        }
        for (Patron p : Patron.values()) {
            if (!grupos.containsKey(p)) {
                modeloPatrones.addElement(p);
            }
        }
        patrones.setSelectedIndex(0);
        mostrarPatron();
    }

    private int cuantos(Patron p) {
        if (informe == null) {
            return 0;
        }
        List<Hallazgo> lista = informe.porPatron().get(p);
        return lista == null ? 0 : lista.size();
    }

    private void mostrarPatron() {
        Patron p = patrones.getSelectedValue();
        modeloEjemplos.clear();
        if (p == null) {
            ficha.setText("");
            return;
        }
        int n = cuantos(p);
        String color = Html.hex(p.antipatron() ? TemaInterfaz.PELIGRO : TemaInterfaz.ACENTO);
        String estado = informe == null ? "" : n == 0
                ? (p.antipatron() ? "No aparece en tu proyecto. ¡Bien!" : "No aparece en tu proyecto todavía.")
                : (p.antipatron() ? "Aparece " + n + (n == 1 ? " vez" : " veces") + ": vale la pena revisarlo."
                : "Lo usas en " + n + (n == 1 ? " lugar." : " lugares."));
        ficha.setText("<html><body style='font-family:sans-serif'>"
                + "<div style='font-size:15pt;color:#" + color + "'><b>" + Html.escapar(p.nombre) + "</b></div>"
                + "<div style='color:#" + Html.hex(TemaInterfaz.TENUE) + "'>" + Html.escapar(p.categoria.nombre)
                + " · " + Html.escapar(estado) + "</div><br>"
                + "<b>Qué es.</b> " + Html.escapar(p.que) + "<br><br>"
                + "<b>" + (p.antipatron() ? "Por qué importa." : "Cuándo usarlo.") + "</b> " + Html.escapar(p.cuando)
                + "<br><br><b>" + (p.antipatron() ? "Cómo salir." : "Cuidado.") + "</b> " + Html.escapar(p.cuidado)
                + "</body></html>");
        ficha.setCaretPosition(0);
        if (informe != null) {
            List<Hallazgo> lista = informe.porPatron().get(p);
            if (lista != null) {
                lista.forEach(modeloEjemplos::addElement);
            }
        }
    }

    private JPanel filaPatron(Patron p, boolean marcado) {
        int n = cuantos(p);
        JPanel celda = new JPanel(new BorderLayout(8, 0));
        celda.setOpaque(true);
        celda.setBackground(marcado ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        JLabel nombre = new JLabel((p.antipatron() ? "⚠ " : "◆ ") + p.nombre);
        Color activo = p.antipatron() ? TemaInterfaz.PELIGRO : TemaInterfaz.TEXTO;
        nombre.setForeground(n > 0 || informe == null ? activo : TemaInterfaz.TENUE);
        JLabel cifra = new JLabel(n > 0 ? String.valueOf(n) : "");
        cifra.setForeground(p.antipatron() ? TemaInterfaz.PELIGRO : TemaInterfaz.ACENTO);
        cifra.setFont(cifra.getFont().deriveFont(java.awt.Font.BOLD));
        celda.add(nombre, BorderLayout.CENTER);
        celda.add(cifra, BorderLayout.EAST);
        return celda;
    }

    private JPanel filaEjemplo(Hallazgo h, boolean marcado) {
        JPanel celda = new JPanel(new BorderLayout());
        celda.setOpaque(true);
        celda.setBackground(marcado ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        Path carpeta = anfitrion.carpeta();
        String ruta = carpeta != null && h.ruta().startsWith(carpeta) ? carpeta.relativize(h.ruta()).toString()
                : h.ruta().getFileName().toString();
        JLabel texto = new JLabel("<html><b>" + Html.escapar(h.tipo()) + "</b>  <font color='#"
                + Html.hex(TemaInterfaz.TENUE) + "'>" + Html.escapar(ruta) + ":" + h.linea() + "</font><br>"
                + Html.escapar(h.senal()) + "</html>");
        texto.setForeground(TemaInterfaz.TEXTO);
        celda.add(texto, BorderLayout.CENTER);
        return celda;
    }
}
