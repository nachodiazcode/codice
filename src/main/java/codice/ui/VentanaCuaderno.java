package codice.ui;

import codice.Atajos;
import codice.TemaInterfaz;
import codice.notas.Apunte;
import codice.notas.Cuaderno;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Notas: el mini Evernote de Códice. A la izquierda se busca y se elige; a la derecha se escribe. Todo se guarda
 * solo, un instante después de dejar de teclear, y vive en un archivo de texto en tu equipo.
 */
final class VentanaCuaderno {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d MMM", new Locale("es"));
    private static final String TODAS = "Todas las etiquetas";
    private static VentanaCuaderno abierta;

    private final Cuaderno cuaderno;
    private final JFrame frame = new JFrame("Notas");
    private final JTextField buscar = new JTextField();
    private final JComboBox<String> filtro = new JComboBox<>();
    private final DefaultListModel<Apunte> modelo = new DefaultListModel<>();
    private final JList<Apunte> lista = new JList<>(modelo);
    private final JTextField titulo = new JTextField();
    private final JTextField etiquetas = new JTextField();
    private final JTextArea texto = new JTextArea();
    private final JLabel estado = new JLabel(" ");
    private final JButton fijar = new JButton("☆ Fijar");
    private final Timer guardado;
    private String actualId = "";
    private boolean cargando;
    private boolean actualizandoFiltro;

    private VentanaCuaderno(Frame padre, Cuaderno cuaderno) {
        this.cuaderno = cuaderno;
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(980, 640);
        frame.setMinimumSize(new Dimension(760, 460));
        frame.setLocationRelativeTo(padre);
        guardado = new Timer(700, e -> guardarActual());
        guardado.setRepeats(false);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                cerrarGuardando();
            }

            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                abierta = null;
            }
        });
        atajos();
        refrescarFiltro();
        refrescarLista(null);
        if (modelo.isEmpty()) {
            nueva();
        } else {
            // Siempre hay una nota abierta: lo que se escribe a la derecha nunca se pierde.
            lista.setSelectedIndex(0);
        }
    }

    static void mostrar(Frame padre, Cuaderno cuaderno) {
        if (abierta == null) {
            abierta = new VentanaCuaderno(padre, cuaderno);
        }
        abierta.frame.setVisible(true);
        abierta.frame.toFront();
    }

    /** Abre las notas con una nota nueva ya escrita (por ejemplo, el código seleccionado en el editor). */
    static void mostrarConNota(Frame padre, Cuaderno cuaderno, String titulo, String contenido, String etiqueta) {
        mostrar(padre, cuaderno);
        abierta.agregarNota(titulo, contenido, etiqueta);
    }

    // ---------------------------------------------------------------- construcción

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.add(izquierda(), BorderLayout.WEST);
        raiz.add(derecha(), BorderLayout.CENTER);
        return raiz;
    }

    private JPanel izquierda() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(TemaInterfaz.FONDO);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        p.setPreferredSize(new Dimension(300, 0));
        JButton nueva = new JButton("+  Nueva nota");
        nueva.addActionListener(e -> nueva());
        buscar.putClientProperty("JTextField.placeholderText", "Buscar en tus notas");
        buscar.getDocument().addDocumentListener(simple(() -> refrescarLista(actualId)));
        filtro.addActionListener(e -> {
            if (!actualizandoFiltro) {
                refrescarLista(actualId);
            }
        });
        JPanel arriba = new JPanel(new BorderLayout(0, 8));
        arriba.setOpaque(false);
        arriba.add(nueva, BorderLayout.NORTH);
        JPanel busqueda = new JPanel(new BorderLayout(0, 6));
        busqueda.setOpaque(false);
        busqueda.add(buscar, BorderLayout.NORTH);
        busqueda.add(filtro, BorderLayout.SOUTH);
        arriba.add(busqueda, BorderLayout.CENTER);
        p.add(arriba, BorderLayout.NORTH);

        lista.setBackground(TemaInterfaz.FONDO);
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setCellRenderer(new Tarjeta());
        lista.setFixedCellHeight(62);
        lista.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && lista.getSelectedValue() != null) {
                abrir(lista.getSelectedValue());
            }
        });
        JScrollPane desplazamiento = new JScrollPane(lista);
        desplazamiento.setBorder(null);
        desplazamiento.getViewport().setBackground(TemaInterfaz.FONDO);
        p.add(desplazamiento, BorderLayout.CENTER);
        return p;
    }

    private JPanel derecha() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(TemaInterfaz.EDITOR);
        p.setBorder(BorderFactory.createEmptyBorder(14, 18, 10, 18));

        titulo.setFont(TemaInterfaz.fuenteMarca(22));
        titulo.setForeground(TemaInterfaz.TEXTO);
        titulo.setBackground(TemaInterfaz.EDITOR);
        titulo.setCaretColor(TemaInterfaz.ACENTO);
        titulo.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        titulo.putClientProperty("JTextField.placeholderText", "Título");
        etiquetas.putClientProperty("JTextField.placeholderText", "etiquetas: trabajo, ideas, urgente");
        etiquetas.setForeground(TemaInterfaz.ACENTO);
        etiquetas.setBackground(TemaInterfaz.EDITOR);
        etiquetas.setBorder(BorderFactory.createEmptyBorder(2, 0, 6, 0));
        JPanel cabecera = new JPanel(new BorderLayout(0, 2));
        cabecera.setOpaque(false);
        cabecera.add(titulo, BorderLayout.NORTH);
        cabecera.add(etiquetas, BorderLayout.CENTER);

        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        barra.setOpaque(false);
        fijar.addActionListener(e -> alternarFijado());
        barra.add(fijar);
        barra.add(accion("☑  Tarea", this::alternarTarea));
        barra.add(accion("◷  Fecha y hora", this::insertarFecha));
        barra.add(accion("Exportar…", this::exportar));
        barra.add(accion("Borrar", this::borrar));
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);
        norte.add(cabecera, BorderLayout.NORTH);
        norte.add(barra, BorderLayout.SOUTH);
        p.add(norte, BorderLayout.NORTH);

        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setTabSize(2);
        texto.setFont(TemaInterfaz.fuenteEditor(14));
        texto.setForeground(TemaInterfaz.TEXTO);
        texto.setBackground(TemaInterfaz.EDITOR);
        texto.setCaretColor(TemaInterfaz.ACENTO);
        texto.setSelectionColor(TemaInterfaz.MARCA);
        texto.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        JScrollPane desplazamiento = new JScrollPane(texto);
        desplazamiento.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, TemaInterfaz.LINEA));
        desplazamiento.getViewport().setBackground(TemaInterfaz.EDITOR);
        p.add(desplazamiento, BorderLayout.CENTER);

        estado.setForeground(TemaInterfaz.TENUE);
        estado.setFont(estado.getFont().deriveFont(12f));
        p.add(estado, BorderLayout.SOUTH);

        DocumentListener cambio = simple(this::cambio);
        titulo.getDocument().addDocumentListener(cambio);
        etiquetas.getDocument().addDocumentListener(cambio);
        texto.getDocument().addDocumentListener(cambio);
        return p;
    }

    private static JButton accion(String nombre, Runnable accion) {
        JButton b = new JButton(nombre);
        b.addActionListener(e -> accion.run());
        return b;
    }

    private static DocumentListener simple(Runnable accion) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                accion.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                accion.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        };
    }

    private void atajos() {
        JComponent raiz = frame.getRootPane();
        raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_N, Atajos.MENU), "nueva");
        raiz.getActionMap().put("nueva", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                nueva();
            }
        });
        raiz.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F, Atajos.MENU), "buscar");
        raiz.getActionMap().put("buscar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                buscar.requestFocusInWindow();
                buscar.selectAll();
            }
        });
    }

    // ---------------------------------------------------------------- lista y edición

    private void refrescarFiltro() {
        actualizandoFiltro = true;
        try {
            Object elegido = filtro.getSelectedItem();
            filtro.removeAllItems();
            filtro.addItem(TODAS);
            for (Map.Entry<String, Integer> e : cuaderno.etiquetas().entrySet()) {
                filtro.addItem("#" + e.getKey() + "  (" + e.getValue() + ")");
            }
            if (elegido != null) {
                for (int i = 0; i < filtro.getItemCount(); i++) {
                    if (filtro.getItemAt(i).equals(elegido)) {
                        filtro.setSelectedIndex(i);
                    }
                }
            }
        } finally {
            actualizandoFiltro = false;
        }
    }

    private String etiquetaElegida() {
        Object o = filtro.getSelectedItem();
        if (o == null || o.equals(TODAS)) {
            return null;
        }
        String t = o.toString();
        int fin = t.indexOf("  (");
        return t.substring(1, fin < 0 ? t.length() : fin);
    }

    private void refrescarLista(String seleccionar) {
        cargando = true;
        try {
            modelo.clear();
            List<Apunte> resultado = cuaderno.consultar(buscar.getText(), etiquetaElegida());
            resultado.forEach(modelo::addElement);
            int indice = -1;
            for (int i = 0; i < resultado.size(); i++) {
                if (resultado.get(i).id().equals(seleccionar)) {
                    indice = i;
                }
            }
            if (indice >= 0) {
                lista.setSelectedIndex(indice);
            }
        } finally {
            cargando = false;
        }
    }

    private void abrir(Apunte a) {
        if (cargando || a.id().equals(actualId)) {
            return;
        }
        guardarActual();
        mostrarApunte(a);
    }

    private void mostrarApunte(Apunte a) {
        cargando = true;
        try {
            actualId = a.id();
            titulo.setText(a.titulo());
            etiquetas.setText(String.join(", ", a.etiquetas()));
            texto.setText(a.texto());
            texto.setCaretPosition(0);
            fijar.setText(a.fijado() ? "★ Fijada" : "☆ Fijar");
            estado.setText(descripcion(a, "Sin cambios"));
        } finally {
            cargando = false;
        }
    }

    private String descripcion(Apunte a, String prefijo) {
        LocalDateTime m = a.modificado();
        String cuando = m.toLocalDate().equals(LocalDate.now()) ? "hoy " + m.format(HORA) : m.format(DIA) + " " + m.format(HORA);
        return prefijo + "  ·  " + a.palabras() + " palabras  ·  modificada " + cuando;
    }

    private void nueva() {
        guardarActual();
        buscar.setText("");
        Apunte a = cuaderno.crear(LocalDateTime.now());
        cuaderno.guardar(a);
        persistir();
        refrescarFiltro();
        refrescarLista(a.id());
        mostrarApunte(a);
        titulo.requestFocusInWindow();
    }

    private void agregarNota(String tituloNota, String contenido, String etiqueta) {
        guardarActual();
        buscar.setText("");
        Apunte a = cuaderno.crear(LocalDateTime.now()).con(tituloNota, contenido,
                etiqueta == null || etiqueta.isBlank() ? List.of() : Cuaderno.parsearEtiquetas(etiqueta), false, LocalDateTime.now());
        cuaderno.guardar(a);
        persistir();
        refrescarFiltro();
        refrescarLista(a.id());
        mostrarApunte(a);
        texto.requestFocusInWindow();
    }

    private void cambio() {
        if (!cargando) {
            estado.setText("Guardando…");
            guardado.restart();
        }
    }

    private Apunte actual() {
        return actualId.isEmpty() ? null : cuaderno.buscar(actualId);
    }

    private void guardarActual() {
        guardado.stop();
        Apunte a = actual();
        if (a == null) {
            return;
        }
        List<String> tags = Cuaderno.parsearEtiquetas(etiquetas.getText());
        boolean igual = a.titulo().equals(titulo.getText()) && a.texto().equals(texto.getText()) && a.etiquetas().equals(tags);
        if (igual) {
            return;
        }
        Apunte nueva = a.con(titulo.getText(), texto.getText(), tags, a.fijado(), LocalDateTime.now());
        cuaderno.guardar(nueva);
        persistir();
        estado.setText(descripcion(nueva, "Guardado ✓"));
        refrescarFiltro();
        refrescarLista(nueva.id());
    }

    private void cerrarGuardando() {
        guardarActual();
        Apunte a = actual();
        // Una nota que nunca se escribió no se queda de adorno.
        if (a != null && a.titulo().isBlank() && a.texto().isBlank() && a.etiquetas().isEmpty()) {
            cuaderno.borrar(a.id());
            persistir();
        }
    }

    private void persistir() {
        try {
            cuaderno.guardarEnDisco();
        } catch (IOException e) {
            estado.setText("No se pudo guardar en el disco: " + e.getMessage());
        }
    }

    private void alternarFijado() {
        guardarActual();
        Apunte a = actual();
        if (a != null) {
            Apunte n = a.con(a.titulo(), a.texto(), a.etiquetas(), !a.fijado(), a.modificado());
            cuaderno.guardar(n);
            persistir();
            fijar.setText(n.fijado() ? "★ Fijada" : "☆ Fijar");
            refrescarLista(n.id());
        }
    }

    /** Convierte la línea del cursor en tarea («- [ ]»), la marca como hecha y la vuelve texto otra vez. */
    private void alternarTarea() {
        try {
            int linea = texto.getLineOfOffset(texto.getCaretPosition());
            int inicio = texto.getLineStartOffset(linea);
            int fin = texto.getLineEndOffset(linea);
            String contenido = texto.getText(inicio, fin - inicio);
            String salto = contenido.endsWith("\n") ? "\n" : "";
            String limpia = salto.isEmpty() ? contenido : contenido.substring(0, contenido.length() - 1);
            String nueva;
            if (limpia.startsWith("- [ ] ")) {
                nueva = "- [x] " + limpia.substring(6);
            } else if (limpia.startsWith("- [x] ") || limpia.startsWith("- [X] ")) {
                nueva = limpia.substring(6);
            } else {
                nueva = "- [ ] " + limpia;
            }
            texto.replaceRange(nueva + salto, inicio, fin);
        } catch (javax.swing.text.BadLocationException e) {
            // La línea cambió mientras se pulsaba el botón.
        }
        texto.requestFocusInWindow();
    }

    private void insertarFecha() {
        texto.replaceSelection(LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM yyyy, HH:mm", new Locale("es"))));
        texto.requestFocusInWindow();
    }

    private void exportar() {
        guardarActual();
        Apunte a = actual();
        if (a == null) {
            return;
        }
        FileDialog dialogo = new FileDialog(frame, "Exportar nota", FileDialog.SAVE);
        dialogo.setFile(Cuaderno.nombreDeArchivo(a));
        dialogo.setVisible(true);
        if (dialogo.getFile() == null) {
            return;
        }
        try {
            Files.writeString(Path.of(dialogo.getDirectory(), dialogo.getFile()), Cuaderno.aMarkdown(a), StandardCharsets.UTF_8);
            estado.setText("Exportada como " + dialogo.getFile());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(frame, "No se pudo exportar: " + e.getMessage());
        }
    }

    private void borrar() {
        Apunte a = actual();
        if (a == null) {
            return;
        }
        boolean vacia = a.titulo().isBlank() && texto.getText().isBlank();
        if (!vacia && JOptionPane.showConfirmDialog(frame, "¿Borrar «" + a.nombre() + "»? No se puede deshacer.", "Notas",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        guardado.stop();
        cuaderno.borrar(a.id());
        persistir();
        actualId = "";
        refrescarFiltro();
        refrescarLista(null);
        if (modelo.isEmpty()) {
            nueva();
        } else {
            lista.setSelectedIndex(0);
        }
    }

    /** Una tarjeta por nota: título en negrita, un renglón de texto y la fecha; las fijadas llevan una estrella. */
    private static final class Tarjeta extends JPanel implements ListCellRenderer<Apunte> {
        private final JLabel nombre = new JLabel();
        private final JLabel vista = new JLabel();
        private final JLabel pie = new JLabel();

        Tarjeta() {
            super(new BorderLayout(0, 1));
            setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
            nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 13f));
            vista.setFont(vista.getFont().deriveFont(12f));
            pie.setFont(pie.getFont().deriveFont(11f));
            JPanel medio = new JPanel(new BorderLayout());
            medio.setOpaque(false);
            medio.add(vista, BorderLayout.CENTER);
            add(nombre, BorderLayout.NORTH);
            add(medio, BorderLayout.CENTER);
            add(pie, BorderLayout.SOUTH);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Apunte> l, Apunte a, int i, boolean sel, boolean foco) {
            nombre.setText((a.fijado() ? "★ " : "") + a.nombre());
            vista.setText(a.vistaPrevia());
            LocalDateTime m = a.modificado();
            String etiquetasTexto = a.etiquetas().isEmpty() ? "" : "   " + String.join(" ", a.etiquetas().stream().map(t -> "#" + t).toList());
            pie.setText((m.toLocalDate().equals(LocalDate.now()) ? "hoy " + m.format(HORA) : m.format(DIA)) + etiquetasTexto);
            setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
            nombre.setForeground(TemaInterfaz.TEXTO);
            vista.setForeground(TemaInterfaz.TENUE);
            pie.setForeground(sel ? TemaInterfaz.TEXTO : new Color(TemaInterfaz.ACENTO.getRed(), TemaInterfaz.ACENTO.getGreen(),
                    TemaInterfaz.ACENTO.getBlue(), 190));
            return this;
        }
    }
}
