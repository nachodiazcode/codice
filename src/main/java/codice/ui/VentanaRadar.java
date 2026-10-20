package codice.ui;

import codice.TemaInterfaz;
import codice.radar.Informe;
import codice.radar.Radar;
import codice.radar.Radar.Funcion;
import codice.radar.Radar.Hallazgo;
import codice.radar.Regla;
import codice.radar.Regla.Gravedad;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * El Radar de calidad en pantalla. Dos modos para el mismo análisis: Aprendiz explica cada hallazgo
 * (por qué importa y cómo arreglarlo); Experto añade la tabla de funciones con sus métricas.
 */
final class VentanaRadar {
    interface Anfitrion {
        Path carpeta();

        List<Path> archivos();

        void abrirEn(Path ruta, int linea);

        String modo();

        void modo(String modo);
    }


    private final Anfitrion anfitrion;
    private final JFrame frame = new JFrame("Radar de calidad");
    private final JLabel puntaje = new JLabel("–");
    private final JLabel veredicto = new JLabel(" ");
    private final JLabel numeros = new JLabel(" ");
    private final JProgressBar progreso = new JProgressBar(0, 100);
    private final JToggleButton aprendiz = new JToggleButton("Aprendiz");
    private final JToggleButton experto = new JToggleButton("Experto");
    private final JComboBox<String> gravedades = new JComboBox<>(
            new String[] {"Toda gravedad", "Importante", "Atención", "Leve"});
    private final JComboBox<String> reglas = new JComboBox<>();
    private final JTextField buscar = new JTextField(16);
    private final ModeloHallazgos modeloHallazgos = new ModeloHallazgos();
    private final ModeloFunciones modeloFunciones = new ModeloFunciones();
    private final JTable tablaHallazgos = new JTable(modeloHallazgos);
    private final JTable tablaFunciones = new JTable(modeloFunciones);
    private final TableRowSorter<ModeloHallazgos> orden = new TableRowSorter<>(modeloHallazgos);
    private final JTextArea detalle = new JTextArea();
    private final JTabbedPane pestanas = new JTabbedPane();
    private final JButton reanalizar = new JButton("Reanalizar");
    private final JButton exportar = new JButton("Exportar informe…");
    private SwingWorker<Informe, Integer> tarea;
    private Informe informe;

    private VentanaRadar(Anfitrion anfitrion) {
        this.anfitrion = anfitrion;
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(1000, 660);
        frame.setMinimumSize(new Dimension(760, 480));
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                if (tarea != null) {
                    tarea.cancel(true);
                }
            }
        });
        aplicarModo(anfitrion.modo());
    }

    static void mostrar(java.awt.Frame padre, Anfitrion anfitrion) {
        VentanaRadar ventana = new VentanaRadar(anfitrion);
        ventana.frame.setLocationRelativeTo(padre);
        ventana.frame.setVisible(true);
        ventana.analizar();
    }

    // ---------------------------------------------------------------- construcción

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 10));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));

        puntaje.setFont(TemaInterfaz.fuenteMarca(46));
        puntaje.setForeground(TemaInterfaz.ACENTO);
        veredicto.setFont(TemaInterfaz.fuenteMarca(16));
        veredicto.setForeground(TemaInterfaz.TEXTO);
        numeros.setForeground(TemaInterfaz.TENUE);
        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new javax.swing.BoxLayout(textos, javax.swing.BoxLayout.Y_AXIS));
        textos.add(veredicto);
        textos.add(numeros);
        JLabel de = new JLabel("/100");
        de.setForeground(TemaInterfaz.TENUE);
        JPanel cifra = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        cifra.setOpaque(false);
        cifra.add(puntaje);
        cifra.add(de);
        JPanel cabecera = new JPanel(new BorderLayout(18, 0));
        cabecera.setOpaque(false);
        cabecera.add(cifra, BorderLayout.WEST);
        cabecera.add(textos, BorderLayout.CENTER);
        progreso.setPreferredSize(new Dimension(160, 8));
        progreso.setStringPainted(false);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 12));
        derecha.setOpaque(false);
        derecha.add(progreso);
        cabecera.add(derecha, BorderLayout.EAST);

        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);
        norte.add(cabecera, BorderLayout.NORTH);
        norte.add(controles(), BorderLayout.SOUTH);
        raiz.add(norte, BorderLayout.NORTH);

        configurarTabla(tablaHallazgos);
        tablaHallazgos.setRowSorter(orden);
        orden.setComparator(0, Comparator.comparingInt((Hallazgo h) -> -h.gravedad().ordinal())
                .thenComparing(h -> h.regla().ordinal()));
        tablaHallazgos.getColumnModel().getColumn(0).setCellRenderer(new RenderGravedad());
        tablaHallazgos.getColumnModel().getColumn(0).setPreferredWidth(92);
        tablaHallazgos.getColumnModel().getColumn(1).setPreferredWidth(230);
        tablaHallazgos.getColumnModel().getColumn(2).setPreferredWidth(280);
        tablaHallazgos.getColumnModel().getColumn(3).setPreferredWidth(300);
        tablaHallazgos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarDetalle();
            }
        });
        abrirConDobleClic(tablaHallazgos, () -> {
            int fila = tablaHallazgos.getSelectedRow();
            return fila < 0 ? null : modeloHallazgos.en(tablaHallazgos.convertRowIndexToModel(fila));
        });

        configurarTabla(tablaFunciones);
        tablaFunciones.setAutoCreateRowSorter(true);
        abrirConDobleClic(tablaFunciones, () -> {
            int fila = tablaFunciones.getSelectedRow();
            if (fila < 0) {
                return null;
            }
            Funcion f = modeloFunciones.en(tablaFunciones.convertRowIndexToModel(fila));
            return new Hallazgo(Regla.FUNCION_LARGA, Gravedad.INFO, f.ruta(), f.linea(), f.nombre());
        });

        detalle.setEditable(false);
        detalle.setLineWrap(true);
        detalle.setWrapStyleWord(true);
        detalle.setBackground(TemaInterfaz.ELEVADO);
        detalle.setForeground(TemaInterfaz.TEXTO);
        detalle.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        detalle.setFont(detalle.getFont().deriveFont(13f));
        JScrollPane desplazamientoDetalle = new JScrollPane(detalle);
        desplazamientoDetalle.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        desplazamientoDetalle.setPreferredSize(new Dimension(100, 130));

        JPanel hallazgosPanel = new JPanel(new BorderLayout(0, 8));
        hallazgosPanel.setOpaque(false);
        hallazgosPanel.add(envolver(tablaHallazgos), BorderLayout.CENTER);
        hallazgosPanel.add(desplazamientoDetalle, BorderLayout.SOUTH);
        pestanas.addTab("Hallazgos", hallazgosPanel);
        pestanas.addTab("Funciones", envolver(tablaFunciones));
        pestanas.setBackground(TemaInterfaz.FONDO);
        raiz.add(pestanas, BorderLayout.CENTER);
        return raiz;
    }

    private JPanel controles() {
        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        izquierda.setOpaque(false);
        aprendiz.addActionListener(e -> aplicarModo("aprendiz"));
        experto.addActionListener(e -> aplicarModo("experto"));
        aprendiz.setToolTipText("Explica por qué importa cada hallazgo y cómo arreglarlo");
        experto.setToolTipText("Añade la tabla de funciones con sus métricas");
        izquierda.add(aprendiz);
        izquierda.add(experto);
        reglas.addItem("Toda regla");
        for (Regla r : Regla.values()) {
            reglas.addItem(r.titulo);
        }
        gravedades.addActionListener(e -> filtrar());
        reglas.addActionListener(e -> filtrar());
        buscar.putClientProperty("JTextField.placeholderText", "Filtrar por archivo o texto");
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        izquierda.add(gravedades);
        izquierda.add(reglas);
        izquierda.add(buscar);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        derecha.setOpaque(false);
        reanalizar.addActionListener(e -> analizar());
        exportar.addActionListener(e -> exportar());
        exportar.setEnabled(false);
        derecha.add(reanalizar);
        derecha.add(exportar);
        fila.add(izquierda, BorderLayout.CENTER);
        fila.add(derecha, BorderLayout.EAST);
        return fila;
    }

    private static void configurarTabla(JTable tabla) {
        tabla.setBackground(TemaInterfaz.FONDO);
        tabla.setForeground(TemaInterfaz.TEXTO);
        tabla.setSelectionBackground(TemaInterfaz.MARCA);
        tabla.setSelectionForeground(TemaInterfaz.TEXTO);
        tabla.setRowHeight(26);
        tabla.setShowGrid(false);
        tabla.setIntercellSpacing(new Dimension(0, 0));
        tabla.setFillsViewportHeight(true);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getTableHeader().setReorderingAllowed(false);
    }

    private static JScrollPane envolver(JTable tabla) {
        JScrollPane desplazamiento = new JScrollPane(tabla);
        desplazamiento.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        desplazamiento.getViewport().setBackground(TemaInterfaz.FONDO);
        return desplazamiento;
    }

    private void abrirConDobleClic(JTable tabla, java.util.function.Supplier<Hallazgo> elegido) {
        Runnable abrir = () -> {
            Hallazgo h = elegido.get();
            if (h != null && h.ruta() != null) {
                anfitrion.abrirEn(h.ruta(), h.linea());
            }
        };
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    abrir.run();
                }
            }
        });
        tabla.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    abrir.run();
                    e.consume();
                }
            }
        });
    }

    // ---------------------------------------------------------------- modos y filtros

    private void aplicarModo(String modo) {
        boolean esExperto = "experto".equals(modo);
        anfitrion.modo(esExperto ? "experto" : "aprendiz");
        aprendiz.setSelected(!esExperto);
        experto.setSelected(esExperto);
        if (esExperto) {
            if (pestanas.getTabCount() < 2) {
                pestanas.addTab("Funciones", envolver(tablaFunciones));
            }
        } else if (pestanas.getTabCount() > 1) {
            pestanas.setSelectedIndex(0);
            pestanas.removeTabAt(1);
        }
        mostrarDetalle();
    }

    private void filtrar() {
        int g = gravedades.getSelectedIndex();
        int r = reglas.getSelectedIndex();
        String texto = buscar.getText().strip().toLowerCase(Locale.ROOT);
        orden.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends ModeloHallazgos, ? extends Integer> entrada) {
                Hallazgo h = modeloHallazgos.en(entrada.getIdentifier());
                if (g > 0 && h.gravedad() != switch (g) {
                    case 1 -> Gravedad.ALERTA;
                    case 2 -> Gravedad.AVISO;
                    default -> Gravedad.INFO;
                }) {
                    return false;
                }
                if (r > 0 && h.regla() != Regla.values()[r - 1]) {
                    return false;
                }
                return texto.isEmpty() || modeloHallazgos.ubicacion(h).toLowerCase(Locale.ROOT).contains(texto)
                        || h.detalle().toLowerCase(Locale.ROOT).contains(texto);
            }
        });
        mostrarDetalle();
    }

    private void mostrarDetalle() {
        int fila = tablaHallazgos.getSelectedRow();
        if (informe == null) {
            detalle.setText("Analizando el proyecto…");
            return;
        }
        if (fila < 0) {
            detalle.setText(informe.hallazgos().isEmpty() ? "Sin hallazgos. Buen trabajo."
                    : "Elige un hallazgo para ver los detalles. Doble clic para ir al código.");
            return;
        }
        Hallazgo h = modeloHallazgos.en(tablaHallazgos.convertRowIndexToModel(fila));
        StringBuilder sb = new StringBuilder();
        sb.append(h.regla().titulo).append("  ·  ").append(h.gravedad().etiqueta).append('\n');
        sb.append(modeloHallazgos.ubicacion(h)).append("  —  ").append(h.detalle()).append('\n');
        if (!"experto".equals(anfitrion.modo())) {
            sb.append("\nPor qué importa: ").append(h.regla().porQue);
            sb.append("\n\nCómo arreglarlo: ").append(h.regla().comoArreglar);
        }
        detalle.setText(sb.toString());
        detalle.setCaretPosition(0);
    }

    // ---------------------------------------------------------------- análisis

    private void analizar() {
        Path raiz = anfitrion.carpeta();
        if (raiz == null) {
            detalle.setText("Abre una carpeta para analizar su proyecto.");
            return;
        }
        if (tarea != null) {
            tarea.cancel(true);
        }
        List<Path> archivos = anfitrion.archivos();
        reanalizar.setEnabled(false);
        exportar.setEnabled(false);
        progreso.setVisible(true);
        progreso.setValue(0);
        puntaje.setText("–");
        veredicto.setText("Analizando…");
        numeros.setText(archivos.size() + " archivos en la carpeta");
        informe = null;
        mostrarDetalle();
        SwingWorker<Informe, Integer> nueva = new SwingWorker<>() {
            @Override
            protected Informe doInBackground() {
                return Radar.analizarProyecto(raiz, archivos, this::publish, this::isCancelled);
            }

            @Override
            protected void process(List<Integer> trozos) {
                progreso.setValue(trozos.get(trozos.size() - 1));
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                try {
                    mostrarInforme(get());
                } catch (Exception e) {
                    veredicto.setText("No se pudo analizar");
                    detalle.setText(String.valueOf(e.getMessage()));
                } finally {
                    reanalizar.setEnabled(true);
                    progreso.setVisible(false);
                }
            }
        };
        tarea = nueva;
        nueva.execute();
    }

    private void mostrarInforme(Informe nuevo) {
        informe = nuevo;
        int p = nuevo.puntaje();
        puntaje.setText(String.valueOf(p));
        puntaje.setForeground(p >= 75 ? TemaInterfaz.ACENTO : p >= 55 ? TemaInterfaz.AVISO : TemaInterfaz.PELIGRO);
        veredicto.setText(nuevo.veredicto());
        numeros.setText(nuevo.archivos() + " archivos · " + nuevo.lineas() + " líneas · " + nuevo.funciones()
                + " funciones · " + nuevo.cuenta(Gravedad.ALERTA) + " importantes · " + nuevo.cuenta(Gravedad.AVISO)
                + " de atención · " + nuevo.cuenta(Gravedad.INFO) + " leves · " + nuevo.milisegundos() + " ms");
        modeloHallazgos.poner(nuevo);
        modeloFunciones.poner(nuevo);
        orden.setSortKeys(List.of(new javax.swing.RowSorter.SortKey(0, javax.swing.SortOrder.ASCENDING)));
        exportar.setEnabled(true);
        filtrar();
        if (tablaHallazgos.getRowCount() > 0) {
            tablaHallazgos.setRowSelectionInterval(0, 0);
        }
        mostrarDetalle();
    }

    private void exportar() {
        if (informe == null) {
            return;
        }
        FileDialog dialogo = new FileDialog(frame, "Exportar informe", FileDialog.SAVE);
        Path carpeta = anfitrion.carpeta();
        if (carpeta != null) {
            dialogo.setDirectory(carpeta.toString());
        }
        dialogo.setFile("radar-informe.md");
        dialogo.setVisible(true);
        if (dialogo.getFile() == null) {
            return;
        }
        Path destino = Path.of(dialogo.getDirectory(), dialogo.getFile());
        try {
            Files.writeString(destino, informe.aMarkdown(!"experto".equals(anfitrion.modo())), StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(frame, "Informe guardado en\n" + destino, "Radar de calidad",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(frame, "No se pudo guardar: " + e.getMessage(), "Radar de calidad",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------------------------------------------------------------- modelos

    private final class ModeloHallazgos extends AbstractTableModel {
        private static final String[] COLUMNAS = {"Gravedad", "Regla", "Archivo", "Detalle"};
        private List<Hallazgo> filas = List.of();

        void poner(Informe nuevo) {
            filas = new ArrayList<>(nuevo.hallazgos());
            fireTableDataChanged();
        }

        Hallazgo en(int fila) {
            return filas.get(fila);
        }

        String ubicacion(Hallazgo h) {
            return (informe == null ? String.valueOf(h.ruta()) : informe.relativa(h.ruta())) + ":" + h.linea();
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int columna) {
            return COLUMNAS[columna];
        }

        @Override
        public Class<?> getColumnClass(int columna) {
            return columna == 0 ? Hallazgo.class : String.class;
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            Hallazgo h = filas.get(fila);
            return switch (columna) {
                case 0 -> h;
                case 1 -> h.regla().titulo;
                case 2 -> ubicacion(h);
                default -> h.detalle();
            };
        }
    }

    private final class ModeloFunciones extends AbstractTableModel {
        private static final String[] COLUMNAS = {"Función", "Archivo", "Líneas", "Ramas", "Niveles"};
        private List<Funcion> filas = List.of();

        void poner(Informe nuevo) {
            filas = new ArrayList<>(nuevo.peoresFunciones());
            fireTableDataChanged();
        }

        Funcion en(int fila) {
            return filas.get(fila);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int columna) {
            return COLUMNAS[columna];
        }

        @Override
        public Class<?> getColumnClass(int columna) {
            return columna >= 2 ? Integer.class : String.class;
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            Funcion f = filas.get(fila);
            return switch (columna) {
                case 0 -> f.nombre();
                case 1 -> (informe == null ? String.valueOf(f.ruta()) : informe.relativa(f.ruta())) + ":" + f.linea();
                case 2 -> f.longitud();
                case 3 -> f.complejidad();
                default -> f.anidacion();
            };
        }
    }

    /** Un punto de color y la palabra: la gravedad se lee sin depender solo del color. */
    private static final class RenderGravedad extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(javax.swing.JTable tabla, Object valor, boolean seleccion,
                                                      boolean foco, int fila, int columna) {
            super.getTableCellRendererComponent(tabla, "", seleccion, foco, fila, columna);
            if (valor instanceof Hallazgo h) {
                Color color = h.gravedad() == Gravedad.ALERTA ? TemaInterfaz.PELIGRO : h.gravedad() == Gravedad.AVISO ? TemaInterfaz.AVISO
                        : TemaInterfaz.TENUE;
                setText("<html><span style='color:" + String.format("#%06X", color.getRGB() & 0xFFFFFF)
                        + "'>●</span>&nbsp; " + h.gravedad().etiqueta + "</html>");
            }
            setFont(getFont().deriveFont(Font.PLAIN));
            return this;
        }
    }
}
