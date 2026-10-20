package codice.ui;

import codice.comun.Html;
import codice.TemaInterfaz;
import codice.pizarra.Historia;
import codice.pizarra.Pizarra;
import codice.tema.Paleta;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.TransferHandler;

/**
 * La pizarra Scrum: cuatro columnas de historias que se arrastran de una a otra.
 * Cada cambio se guarda al momento y se comparte solo por GitHub.
 */
final class VentanaPizarra {
    private static final int[] PUNTOS = {0, 1, 2, 3, 5, 8, 13, 21};
    private static final DateTimeFormatter CORTA = DateTimeFormatter.ofPattern("d MMM", new Locale("es"));

    private final ServicioPizarra servicio;
    private final JFrame frame;
    private final JLabel titulo = new JLabel(" ");
    private final JLabel resumen = new JLabel(" ");
    private final JLabel estado = new JLabel(" ");
    private final JTextField filtro = new JTextField(14);
    private final List<DefaultListModel<Historia>> modelos = new ArrayList<>();
    private final List<JLabel> cabezas = new ArrayList<>();
    private final List<JList<Historia>> listas = new ArrayList<>();
    private boolean soloMias;

    private VentanaPizarra(ServicioPizarra servicio, String proyecto) {
        this.servicio = servicio;
        frame = new JFrame("Pizarra · " + proyecto);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(1180, 720);
        frame.setMinimumSize(new Dimension(820, 480));
        armar();
        servicio.alCambiar(this::recargar);
        servicio.activar();
        recargar();
    }

    private static VentanaPizarra abierta;

    static void mostrar(java.awt.Window dueno, ServicioPizarra servicio, String proyecto) {
        if (abierta != null && abierta.frame.isDisplayable()) {
            abierta.frame.toFront();
            abierta.recargar();
            return;
        }
        abierta = new VentanaPizarra(servicio, proyecto);
        abierta.frame.setLocationRelativeTo(dueno);
        abierta.frame.setVisible(true);
        servicio.sincronizar();
    }

    private void armar() {
        JPanel raiz = new JPanel(new BorderLayout(0, 10));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));

        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 18f));
        titulo.setForeground(TemaInterfaz.TEXTO);
        resumen.setForeground(TemaInterfaz.TENUE);
        JPanel textos = new JPanel(new GridLayout(2, 1));
        textos.setOpaque(false);
        textos.add(titulo);
        textos.add(resumen);

        JButton nueva = new JButton("+ Nueva historia");
        nueva.addActionListener(e -> editar(null, Pizarra.COLUMNAS.get(0).id()));
        JButton sprint = new JButton("Sprint…");
        sprint.addActionListener(e -> editarSprint());
        JButton sincronizar = new JButton("Sincronizar");
        sincronizar.addActionListener(e -> servicio.sincronizar());
        JCheckBox mias = new JCheckBox("Solo mías");
        mias.setOpaque(false);
        mias.setForeground(TemaInterfaz.TEXTO);
        mias.addActionListener(e -> {
            soloMias = mias.isSelected();
            recargar();
        });
        filtro.putClientProperty("JTextField.placeholderText", "Buscar historia");
        filtro.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                recargar();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                recargar();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        acciones.setOpaque(false);
        acciones.add(filtro);
        acciones.add(mias);
        acciones.add(sprint);
        acciones.add(sincronizar);
        acciones.add(nueva);
        JPanel cabeza = new JPanel(new BorderLayout());
        cabeza.setOpaque(false);
        cabeza.add(textos, BorderLayout.WEST);
        cabeza.add(acciones, BorderLayout.EAST);
        raiz.add(cabeza, BorderLayout.NORTH);

        JPanel columnas = new JPanel(new GridLayout(1, Pizarra.COLUMNAS.size(), 10, 0));
        columnas.setOpaque(false);
        for (Pizarra.Columna c : Pizarra.COLUMNAS) {
            columnas.add(columna(c));
        }
        raiz.add(columnas, BorderLayout.CENTER);

        estado.setForeground(TemaInterfaz.TENUE);
        estado.setFont(estado.getFont().deriveFont(11f));
        JLabel ayuda = new JLabel("Arrastra las tarjetas entre columnas · doble clic para editar");
        ayuda.setForeground(TemaInterfaz.TENUE);
        ayuda.setFont(ayuda.getFont().deriveFont(11f));
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.add(estado, BorderLayout.WEST);
        pie.add(ayuda, BorderLayout.EAST);
        raiz.add(pie, BorderLayout.SOUTH);
        frame.setContentPane(raiz);
    }

    private JComponent columna(Pizarra.Columna c) {
        DefaultListModel<Historia> modelo = new DefaultListModel<>();
        JList<Historia> lista = new JList<>(modelo);
        modelos.add(modelo);
        listas.add(lista);
        lista.setBackground(TemaInterfaz.EDITOR);
        lista.setCellRenderer((l, h, i, sel, foco) -> tarjeta(h, sel));
        lista.setDragEnabled(true);
        lista.setDropMode(DropMode.INSERT);
        lista.setTransferHandler(new Arrastre(c.id(), modelo));
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = lista.locationToIndex(e.getPoint());
                if (e.getClickCount() == 2 && i >= 0 && lista.getCellBounds(i, i).contains(e.getPoint())) {
                    editar(modelo.get(i), c.id());
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                menu(e, lista, modelo);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                menu(e, lista, modelo);
            }
        });
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(TemaInterfaz.EDITOR);

        JLabel cabeza = new JLabel(c.nombre());
        cabeza.setForeground(TemaInterfaz.TEXTO);
        cabeza.setFont(cabeza.getFont().deriveFont(Font.BOLD, 13f));
        cabezas.add(cabeza);
        JButton mas = new JButton("+");
        mas.putClientProperty("JButton.buttonType", "borderless");
        mas.setToolTipText("Nueva historia en " + c.nombre());
        mas.addActionListener(e -> editar(null, c.id()));
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.setBorder(BorderFactory.createEmptyBorder(8, 10, 6, 4));
        arriba.add(cabeza, BorderLayout.CENTER);
        arriba.add(mas, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(TemaInterfaz.EDITOR);
        panel.setBorder(BorderFactory.createMatteBorder(3, 0, 0, 0, colorColumna(c.id())));
        panel.add(arriba, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private Component tarjeta(Historia h, boolean sel) {
        JPanel tarjeta = new JPanel(new BorderLayout(0, 4));
        tarjeta.setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.ELEVADO);
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(4, 8, 4, 8, TemaInterfaz.EDITOR),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        JLabel id = new JLabel(h.id());
        id.setForeground(TemaInterfaz.TENUE);
        id.setFont(id.getFont().deriveFont(10.5f));
        JLabel texto = new JLabel("<html><body style='width:170px'>" + Html.escapar(h.titulo()) + "</body></html>");
        texto.setForeground(TemaInterfaz.TEXTO);
        JPanel fichas = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        fichas.setOpaque(false);
        if (h.puntos() > 0) {
            fichas.add(ficha(h.puntos() + " pts", Paleta.actual().funcion()));
        }
        if (!h.responsable().isBlank()) {
            fichas.add(ficha("@" + h.responsable(), Paleta.actual().clave2()));
        }
        if (h.vence() != null) {
            long dias = ChronoUnit.DAYS.between(LocalDate.now(), h.vence());
            Color c = h.hecha() ? TemaInterfaz.TENUE : dias < 0 ? Paleta.actual().clave()
                    : dias <= 1 ? Paleta.actual().numero() : TemaInterfaz.TENUE;
            String cuando = dias == 0 ? "hoy" : dias == 1 ? "mañana" : h.vence().format(CORTA);
            fichas.add(ficha("vence " + cuando, c));
        }
        tarjeta.add(id, BorderLayout.NORTH);
        tarjeta.add(texto, BorderLayout.CENTER);
        if (fichas.getComponentCount() > 0) {
            tarjeta.add(fichas, BorderLayout.SOUTH);
        }
        return tarjeta;
    }

    private static JLabel ficha(String texto, Color color) {
        JLabel l = new JLabel(texto);
        l.setForeground(color);
        l.setFont(l.getFont().deriveFont(11f));
        return l;
    }

    private void menu(MouseEvent e, JList<Historia> lista, DefaultListModel<Historia> modelo) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int i = lista.locationToIndex(e.getPoint());
        if (i < 0) {
            return;
        }
        lista.setSelectedIndex(i);
        Historia h = modelo.get(i);
        JPopupMenu m = new JPopupMenu();
        JMenuItem editarItem = new JMenuItem("Editar…");
        editarItem.addActionListener(a -> editar(h, h.columna()));
        m.add(editarItem);
        m.addSeparator();
        for (Pizarra.Columna c : Pizarra.COLUMNAS) {
            if (!c.id().equals(h.columna())) {
                JMenuItem mover = new JMenuItem("Mover a " + c.nombre());
                mover.addActionListener(a -> servicio.guardar(h.mover(c.id(), alFinal(c.id()), servicio.yo())));
                m.add(mover);
            }
        }
        m.addSeparator();
        JMenuItem borrar = new JMenuItem("Borrar…");
        borrar.addActionListener(a -> confirmarBorrar(h));
        m.add(borrar);
        m.show(lista, e.getX(), e.getY());
    }

    private void recargar() {
        estado.setText((servicio.compartida() ? "● Compartida con GitHub · " : "○ ") + servicio.estado());
        Pizarra p = servicio.pizarra();
        if (p == null) {
            titulo.setText("Pizarra");
            resumen.setText("Preparando…");
            return;
        }
        String q = filtro.getText().strip().toLowerCase(Locale.ROOT);
        List<Historia> todas = p.historias();
        int total = 0;
        int hechos = 0;
        for (Historia h : todas) {
            total += h.puntos();
            if (h.hecha()) {
                hechos += h.puntos();
            }
        }
        LocalDate fin = p.finSprint();
        titulo.setText(p.sprint());
        String quedan = fin == null ? "" : " · " + diasRestantes(fin);
        resumen.setText(todas.size() + " historias · " + hechos + " de " + total + " puntos hechos" + quedan);
        for (int k = 0; k < Pizarra.COLUMNAS.size(); k++) {
            String col = Pizarra.COLUMNAS.get(k).id();
            DefaultListModel<Historia> m = modelos.get(k);
            m.clear();
            int puntos = 0;
            int n = 0;
            for (Historia h : todas) {
                if (!h.columna().equals(col)) {
                    continue;
                }
                if (soloMias && !h.responsable().equalsIgnoreCase(servicio.yo())) {
                    continue;
                }
                if (!q.isEmpty() && !(h.titulo() + " " + h.id() + " " + h.responsable())
                        .toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                m.addElement(h);
                puntos += h.puntos();
                n++;
            }
            cabezas.get(k).setText(Pizarra.COLUMNAS.get(k).nombre() + "   " + n
                    + (puntos > 0 ? " · " + puntos + " pts" : ""));
        }
    }

    private static String diasRestantes(LocalDate fin) {
        long d = ChronoUnit.DAYS.between(LocalDate.now(), fin);
        if (d < 0) {
            return "el sprint terminó";
        }
        return d == 0 ? "el sprint termina hoy" : d == 1 ? "queda 1 día" : "quedan " + d + " días";
    }

    private double alFinal(String columna) {
        double max = 0;
        Pizarra p = servicio.pizarra();
        if (p != null) {
            for (Historia h : p.historias()) {
                if (h.columna().equals(columna)) {
                    max = Math.max(max, h.orden());
                }
            }
        }
        return max + 1;
    }

    private void editar(Historia actual, String columna) {
        if (servicio.pizarra() == null) {
            return;
        }
        JTextField tituloCampo = new JTextField(actual == null ? "" : actual.titulo(), 30);
        tituloCampo.putClientProperty("JTextField.placeholderText", "Como cliente quiero pagar con tarjeta");
        JTextArea descripcion = new JTextArea(actual == null ? "" : actual.descripcion(), 5, 30);
        descripcion.setLineWrap(true);
        descripcion.setWrapStyleWord(true);
        JComboBox<String> puntos = new JComboBox<>();
        for (int p : PUNTOS) {
            puntos.addItem(p == 0 ? "Sin estimar" : p + " puntos");
        }
        int puntosActual = actual == null ? 0 : actual.puntos();
        for (int i = 0; i < PUNTOS.length; i++) {
            if (PUNTOS[i] == puntosActual) {
                puntos.setSelectedIndex(i);
            }
        }
        JTextField responsable = new JTextField(actual == null ? servicio.yo() : actual.responsable(), 18);
        JCheckBox conFecha = new JCheckBox("Tiene fecha límite", actual != null && actual.vence() != null);
        LocalDate base = actual != null && actual.vence() != null ? actual.vence() : LocalDate.now().plusDays(3);
        JSpinner fecha = new JSpinner(new SpinnerDateModel(
                Date.from(base.atStartOfDay(ZoneId.systemDefault()).toInstant()), null, null,
                java.util.Calendar.DAY_OF_MONTH));
        fecha.setEditor(new JSpinner.DateEditor(fecha, "dd/MM/yyyy"));
        fecha.setEnabled(conFecha.isSelected());
        conFecha.addActionListener(e -> fecha.setEnabled(conFecha.isSelected()));
        JComboBox<String> columnaCampo = new JComboBox<>();
        int sel = 0;
        for (int i = 0; i < Pizarra.COLUMNAS.size(); i++) {
            columnaCampo.addItem(Pizarra.COLUMNAS.get(i).nombre());
            if (Pizarra.COLUMNAS.get(i).id().equals(actual == null ? columna : actual.columna())) {
                sel = i;
            }
        }
        columnaCampo.setSelectedIndex(sel);

        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        fila(p, c, 0, "Historia", tituloCampo);
        fila(p, c, 1, "Detalle", new JScrollPane(descripcion));
        fila(p, c, 2, "Puntos", puntos);
        fila(p, c, 3, "Responsable", responsable);
        JPanel fechaFila = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        fechaFila.add(conFecha);
        fechaFila.add(fecha);
        fila(p, c, 4, "Vence", fechaFila);
        fila(p, c, 5, "Columna", columnaCampo);

        Object[] botones = actual == null ? new Object[] {"Crear", "Cancelar"}
                : new Object[] {"Guardar", "Cancelar", "Borrar"};
        while (true) {
            int r = JOptionPane.showOptionDialog(frame, p, actual == null ? "Nueva historia" : actual.id(),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, botones, botones[0]);
            if (r == 2) {
                confirmarBorrar(actual);
                return;
            }
            if (r != 0) {
                return;
            }
            if (tituloCampo.getText().isBlank()) {
                JOptionPane.showMessageDialog(frame, "Escribe la historia en una frase.");
                continue;
            }
            break;
        }
        String col = Pizarra.COLUMNAS.get(columnaCampo.getSelectedIndex()).id();
        LocalDate vence = conFecha.isSelected()
                ? ((Date) fecha.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate() : null;
        String id = actual == null ? Pizarra.nuevoId() : actual.id();
        double orden = actual != null && actual.columna().equals(col) ? actual.orden() : alFinal(col);
        servicio.guardar(new Historia(id, tituloCampo.getText(), descripcion.getText(),
                PUNTOS[puntos.getSelectedIndex()], responsable.getText(), vence, col, orden, servicio.yo(),
                Instant.now()));
    }

    private static void fila(JPanel p, GridBagConstraints c, int y, String nombre, JComponent campo) {
        c.gridy = y;
        c.gridx = 0;
        c.weightx = 0;
        p.add(new JLabel(nombre), c);
        c.gridx = 1;
        c.weightx = 1;
        p.add(campo, c);
    }

    private void confirmarBorrar(Historia h) {
        if (JOptionPane.showConfirmDialog(frame, "¿Borrar " + h.id() + " «" + h.titulo() + "»? Se borra para todo el equipo.",
                "Borrar historia", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            servicio.borrar(h.id());
        }
    }

    private void editarSprint() {
        Pizarra p = servicio.pizarra();
        if (p == null) {
            return;
        }
        JTextField nombre = new JTextField(p.sprint(), 20);
        LocalDate fin = p.finSprint() == null ? LocalDate.now().plusWeeks(2) : p.finSprint();
        JSpinner fecha = new JSpinner(new SpinnerDateModel(
                Date.from(fin.atStartOfDay(ZoneId.systemDefault()).toInstant()), null, null,
                java.util.Calendar.DAY_OF_MONTH));
        fecha.setEditor(new JSpinner.DateEditor(fecha, "dd/MM/yyyy"));
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        panel.add(new JLabel("Nombre del sprint"));
        panel.add(nombre);
        panel.add(new JLabel("Termina el"));
        panel.add(fecha);
        if (JOptionPane.showConfirmDialog(frame, panel, "Sprint", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            servicio.sprint(nombre.getText(),
                    ((Date) fecha.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        }
    }

    private static Color colorColumna(String id) {
        Paleta p = Paleta.actual();
        return switch (id) {
            case "por-hacer" -> p.funcion();
            case "haciendo" -> p.numero();
            case "revision" -> p.clave2();
            default -> p.cadena();
        };
    }


    /** Arrastrar una tarjeta a otra columna, o a otro lugar de la misma. */
    private final class Arrastre extends TransferHandler {
        private final String columna;
        private final DefaultListModel<Historia> modelo;

        Arrastre(String columna, DefaultListModel<Historia> modelo) {
            this.columna = columna;
            this.modelo = modelo;
        }

        @Override
        public int getSourceActions(JComponent c) {
            return MOVE;
        }

        @Override
        protected Transferable createTransferable(JComponent c) {
            @SuppressWarnings("unchecked")
            Historia h = ((JList<Historia>) c).getSelectedValue();
            return h == null ? null : new StringSelection(h.id());
        }

        @Override
        public boolean canImport(TransferSupport soporte) {
            return soporte.isDrop() && soporte.isDataFlavorSupported(DataFlavor.stringFlavor);
        }

        @Override
        public boolean importData(TransferSupport soporte) {
            if (!canImport(soporte)) {
                return false;
            }
            String id;
            try {
                id = (String) soporte.getTransferable().getTransferData(DataFlavor.stringFlavor);
            } catch (Exception e) {
                return false;
            }
            Pizarra p = servicio.pizarra();
            Historia h = p == null ? null : p.porId().get(id);
            if (h == null) {
                return false;
            }
            int indice = ((JList.DropLocation) soporte.getDropLocation()).getIndex();
            List<Historia> otras = new ArrayList<>();
            int saltadas = 0;
            for (int i = 0; i < modelo.size(); i++) {
                if (modelo.get(i).id().equals(id)) {
                    if (i < indice) {
                        saltadas++;
                    }
                    continue;
                }
                otras.add(modelo.get(i));
            }
            indice = Math.max(0, Math.min(otras.size(), indice - saltadas));
            double antes = indice > 0 ? otras.get(indice - 1).orden() : (otras.isEmpty() ? 0 : otras.get(0).orden() - 2);
            double despues = indice < otras.size() ? otras.get(indice).orden() : antes + 2;
            servicio.guardar(h.mover(columna, (antes + despues) / 2, servicio.yo()));
            return true;
        }
    }
}
