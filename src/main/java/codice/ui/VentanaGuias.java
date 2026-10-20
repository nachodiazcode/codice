package codice.ui;

import codice.TemaInterfaz;
import codice.comun.ArchivoSeguro;
import codice.comun.Html;
import codice.guias.Avance;
import codice.guias.Biblioteca;
import codice.guias.Comprobador;
import codice.guias.Guia;
import codice.guias.LectorGuia;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.HyperlinkEvent;

/**
 * «Guías paso a paso»: tutoriales para quien hace frontend o diseño y no se lleva bien con Docker, la nube
 * o la terminal. Cada paso explica el porqué, trae los comandos listos (con tus datos ya puestos), crea los
 * archivos en tu proyecto y comprueba que quedó bien. El avance se guarda.
 */
final class VentanaGuias {
    interface Anfitrion {
        Path carpeta();

        /** Corre el comando en la consola de Códice, en la carpeta del proyecto. */
        void ejecutar(String comando);

        void abrir(Path archivo);
    }

    private static VentanaGuias abierta;

    private final Anfitrion anfitrion;
    private final Avance avance;
    private final JFrame frame = new JFrame("Guías paso a paso");
    private final DefaultListModel<Guia> modeloGuias = new DefaultListModel<>();
    private final JList<Guia> guias = new JList<>(modeloGuias);
    private final DefaultListModel<Integer> modeloPasos = new DefaultListModel<>();
    private final JList<Integer> pasos = new JList<>(modeloPasos);
    private final JLabel titulo = new JLabel(" ");
    private final JLabel resumen = new JLabel(" ");
    private final JPanel datos = new JPanel(new GridBagLayout());
    private final JPanel contenido = new Lamina();
    private final JScrollPane scrollContenido = new JScrollPane(contenido);
    private final JLabel estado = new JLabel(" ");
    private final JButton anterior = new JButton("◀ Anterior");
    private final JButton comprobar = new JButton("Comprobar");
    private final JButton siguiente = new JButton("Hecho ✓  Siguiente ▶");
    private final Map<String, JTextField> campos = new LinkedHashMap<>();
    private final Timer refresco;
    private Guia guia;
    private int paso;

    private VentanaGuias(Anfitrion anfitrion, Avance avance) {
        this.anfitrion = anfitrion;
        this.avance = avance;
        refresco = new Timer(350, e -> mostrarPaso());
        refresco.setRepeats(false);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(armar());
        frame.setSize(1120, 740);
        frame.setMinimumSize(new Dimension(820, 520));
        for (Guia g : Biblioteca.cargar()) {
            modeloGuias.addElement(g);
        }
    }

    static void mostrar(Frame padre, Anfitrion anfitrion, Avance avance) {
        mostrar(padre, anfitrion, avance, null);
    }

    /** Abre las guías; con {@code guiaId} va directo a esa guía, en el paso donde se quedó. */
    static void mostrar(Frame padre, Anfitrion anfitrion, Avance avance, String guiaId) {
        if (abierta == null || !abierta.frame.isDisplayable()) {
            abierta = new VentanaGuias(anfitrion, avance);
            abierta.frame.setLocationRelativeTo(padre);
            if (!abierta.modeloGuias.isEmpty() && guiaId == null) {
                abierta.guias.setSelectedIndex(0);
            }
        }
        if (guiaId != null) {
            for (int i = 0; i < abierta.modeloGuias.size(); i++) {
                if (abierta.modeloGuias.get(i).id().equals(guiaId)) {
                    abierta.guias.setSelectedIndex(i);
                    abierta.guias.ensureIndexIsVisible(i);
                }
            }
        }
        abierta.frame.setVisible(true);
        abierta.frame.toFront();
    }

    // ---------------------------------------------------------------- armado

    private JComponent armar() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(TemaInterfaz.FONDO);

        // Izquierda: el catálogo de guías.
        JLabel encabezado = new JLabel("Guías paso a paso");
        encabezado.setFont(TemaInterfaz.fuenteMarca(18));
        encabezado.setForeground(TemaInterfaz.ACENTO);
        JLabel sub = new JLabel("Docker, nube y terminal para frontend y diseño");
        sub.setForeground(TemaInterfaz.TENUE);
        sub.setFont(sub.getFont().deriveFont(11f));
        JPanel cabeza = new JPanel();
        cabeza.setOpaque(false);
        cabeza.setLayout(new BoxLayout(cabeza, BoxLayout.Y_AXIS));
        cabeza.setBorder(BorderFactory.createEmptyBorder(14, 14, 10, 14));
        cabeza.add(encabezado);
        cabeza.add(sub);
        guias.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        guias.setBackground(TemaInterfaz.FONDO);
        guias.setCellRenderer((l, g, i, marcada, foco) -> tarjeta(g, marcada));
        guias.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && guias.getSelectedValue() != null) {
                abrirGuia(guias.getSelectedValue());
            }
        });
        JScrollPane scrollGuias = new JScrollPane(guias);
        scrollGuias.setBorder(null);
        scrollGuias.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JButton propias = new JButton("Escribir mis guías…");
        propias.setToolTipText("Deja archivos .md en ~/.codice/guias y aparecen aquí");
        propias.addActionListener(e -> abrirCarpetaPropia());
        JPanel pieGuias = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 10));
        pieGuias.setOpaque(false);
        pieGuias.add(propias);
        JPanel izquierda = new JPanel(new BorderLayout());
        izquierda.setBackground(TemaInterfaz.FONDO);
        izquierda.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, TemaInterfaz.LINEA));
        izquierda.add(cabeza, BorderLayout.NORTH);
        izquierda.add(scrollGuias, BorderLayout.CENTER);
        izquierda.add(pieGuias, BorderLayout.SOUTH);
        izquierda.setPreferredSize(new Dimension(300, 100));

        // Derecha: la guía abierta.
        titulo.setFont(TemaInterfaz.fuenteMarca(20));
        titulo.setForeground(TemaInterfaz.TEXTO);
        resumen.setForeground(TemaInterfaz.TENUE);
        datos.setOpaque(false);
        JPanel arriba = new JPanel();
        arriba.setOpaque(false);
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.setBorder(BorderFactory.createEmptyBorder(14, 18, 8, 18));
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        resumen.setAlignmentX(Component.LEFT_ALIGNMENT);
        datos.setAlignmentX(Component.LEFT_ALIGNMENT);
        arriba.add(titulo);
        arriba.add(Box.createVerticalStrut(2));
        arriba.add(resumen);
        arriba.add(Box.createVerticalStrut(8));
        arriba.add(datos);

        pasos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pasos.setBackground(TemaInterfaz.FONDO);
        pasos.setFixedCellHeight(30);
        pasos.setCellRenderer((l, i, indice, marcado, foco) -> filaPaso(i, marcado));
        pasos.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && pasos.getSelectedValue() != null && guia != null) {
                paso = pasos.getSelectedValue();
                avance.ultimo(guia.id(), paso);
                guardar();
                mostrarPaso();
            }
        });
        JScrollPane scrollPasos = new JScrollPane(pasos);
        scrollPasos.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPasos.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 1, TemaInterfaz.LINEA));
        scrollPasos.setPreferredSize(new Dimension(250, 100));

        contenido.setBackground(TemaInterfaz.EDITOR);
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 22, 22, 22));
        scrollContenido.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, TemaInterfaz.LINEA));
        scrollContenido.getVerticalScrollBar().setUnitIncrement(18);
        scrollContenido.getViewport().setBackground(TemaInterfaz.EDITOR);

        JSplitPane centro = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, scrollPasos, scrollContenido);
        centro.setBorder(null);
        centro.setDividerSize(4);
        centro.setDividerLocation(250);
        scrollPasos.setMinimumSize(new Dimension(180, 100));

        estado.setForeground(TemaInterfaz.TENUE);
        anterior.addActionListener(e -> ir(paso - 1));
        comprobar.putClientProperty("JButton.buttonType", "roundRect");
        comprobar.addActionListener(e -> comprobarPaso());
        siguiente.putClientProperty("JButton.buttonType", "roundRect");
        siguiente.addActionListener(e -> {
            avance.marcar(guia.id(), paso, true);
            guardar();
            if (paso + 1 < guia.pasos().size()) {
                ir(paso + 1);
            } else {
                pasos.repaint();
                guias.repaint();
                estado.setForeground(TemaInterfaz.EXITO);
                estado.setText("¡Terminaste la guía! 🎉");
            }
        });
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.setOpaque(false);
        botones.add(anterior);
        botones.add(comprobar);
        botones.add(siguiente);
        JPanel pie = new JPanel(new BorderLayout(12, 0));
        pie.setOpaque(false);
        pie.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(10, 18, 10, 14)));
        pie.add(estado, BorderLayout.CENTER);
        pie.add(botones, BorderLayout.EAST);

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.setBackground(TemaInterfaz.FONDO);
        derecha.add(arriba, BorderLayout.NORTH);
        derecha.add(centro, BorderLayout.CENTER);
        derecha.add(pie, BorderLayout.SOUTH);

        raiz.add(izquierda, BorderLayout.WEST);
        raiz.add(derecha, BorderLayout.CENTER);
        return raiz;
    }

    // ---------------------------------------------------------------- navegación

    private void abrirGuia(Guia g) {
        guia = g;
        titulo.setText(g.titulo());
        resumen.setText("<html><div style='width:640px'>" + Html.escapar(g.resumen()) + "</div></html>");
        armarDatos();
        modeloPasos.clear();
        for (int i = 0; i < g.pasos().size(); i++) {
            modeloPasos.addElement(i);
        }
        int ultimo = Math.min(avance.ultimo(g.id()), g.pasos().size() - 1);
        pasos.setSelectedIndex(Math.max(0, ultimo));
        paso = Math.max(0, ultimo);
        mostrarPaso();
    }

    private void ir(int indice) {
        if (guia != null && indice >= 0 && indice < guia.pasos().size()) {
            pasos.setSelectedIndex(indice);
            pasos.ensureIndexIsVisible(indice);
        }
    }

    private void armarDatos() {
        datos.removeAll();
        campos.clear();
        if (guia.variables().isEmpty()) {
            datos.setVisible(false);
            return;
        }
        datos.setVisible(true);
        Map<String, String> valores = avance.datos(guia.id());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 0, 2, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        c.gridx = 0;
        c.gridwidth = 3;
        JLabel tusDatos = new JLabel("Tus datos (se usan en los comandos)");
        tusDatos.setForeground(TemaInterfaz.TENUE);
        tusDatos.setFont(tusDatos.getFont().deriveFont(11f));
        datos.add(tusDatos, c);
        c.gridwidth = 1;
        for (Guia.Variable v : guia.variables()) {
            c.gridy++;
            c.gridx = 0;
            JLabel nombre = new JLabel(v.nombre());
            nombre.setFont(TemaInterfaz.fuenteMono(12));
            nombre.setForeground(TemaInterfaz.ACENTO);
            nombre.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
            datos.add(nombre, c);
            c.gridx = 1;
            JTextField campo = new JTextField(valores.getOrDefault(v.nombre(), ""), 22);
            campo.putClientProperty("JTextField.placeholderText", v.porDefecto());
            campo.setFont(TemaInterfaz.fuenteMono(12));
            campo.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    cambio(v.nombre(), campo);
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    cambio(v.nombre(), campo);
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    cambio(v.nombre(), campo);
                }
            });
            campos.put(v.nombre(), campo);
            datos.add(campo, c);
            c.gridx = 2;
            JLabel ayuda = new JLabel(v.ayuda());
            ayuda.setForeground(TemaInterfaz.TENUE);
            ayuda.setFont(ayuda.getFont().deriveFont(11f));
            datos.add(ayuda, c);
        }
        datos.revalidate();
    }

    private void cambio(String nombre, JTextField campo) {
        String valor = campo.getText().strip();
        boolean seguro = Guia.valorSeguro(valor);
        campo.putClientProperty("JComponent.outline", seguro ? null : "error");
        campo.setToolTipText(seguro ? null : "Solo letras, números y . _ - : / @ (sin espacios ni comillas)");
        avance.datos(guia.id()).put(nombre, valor);
        guardar();
        refresco.restart();
    }

    private boolean datosSeguros() {
        for (Map.Entry<String, String> e : avance.datos(guia.id()).entrySet()) {
            if (!Guia.valorSeguro(e.getValue())) {
                avisar(false, "El dato «" + e.getKey() + "» tiene caracteres que no van en un comando. Corrígelo arriba.");
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- el paso

    private void mostrarPaso() {
        contenido.removeAll();
        if (guia == null || guia.pasos().isEmpty()) {
            contenido.revalidate();
            contenido.repaint();
            return;
        }
        Guia.Paso p = guia.pasos().get(paso);
        Map<String, String> valores = avance.datos(guia.id());
        JLabel numero = new JLabel("PASO " + (paso + 1) + " DE " + guia.pasos().size()
                + (avance.hecho(guia.id(), paso) ? "  ·  ✓ HECHO" : ""));
        numero.setForeground(avance.hecho(guia.id(), paso) ? TemaInterfaz.EXITO : TemaInterfaz.TENUE);
        numero.setFont(numero.getFont().deriveFont(11f));
        JLabel nombre = new JLabel(p.titulo());
        nombre.setFont(TemaInterfaz.fuenteMarca(19));
        nombre.setForeground(TemaInterfaz.TEXTO);
        agregar(numero);
        agregar(nombre);
        contenido.add(Box.createVerticalStrut(8));
        for (Guia.Bloque b : p.bloques()) {
            String texto = guia.completar(b.contenido(), valores);
            agregar(b.tipo() == Guia.Bloque.Tipo.TEXTO ? prosa(texto) : codigo(b, texto));
            contenido.add(Box.createVerticalStrut(10));
        }
        contenido.add(Box.createVerticalGlue());
        contenido.revalidate();
        contenido.repaint();
        SwingUtilities.invokeLater(() -> scrollContenido.getVerticalScrollBar().setValue(0));
        anterior.setEnabled(paso > 0);
        comprobar.setVisible(!p.verificar().isEmpty());
        comprobar.setToolTipText(p.verificar().isEmpty() ? null : "Corre: " + guia.completar(p.verificar(), valores));
        siguiente.setText(paso + 1 < guia.pasos().size() ? "Hecho ✓  Siguiente ▶" : "Terminar ✓");
        estado.setText(" ");
        pasos.repaint();
        guias.repaint();
    }

    private void agregar(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        contenido.add(c);
    }

    private JComponent prosa(String markdown) {
        JEditorPane pane = new Prosa();
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        pane.setFont(pane.getFont().deriveFont(14f));
        pane.setForeground(TemaInterfaz.TEXTO);
        Color consejo = mezclar(TemaInterfaz.EDITOR, TemaInterfaz.ACENTO, 0.14);
        Color aviso = mezclar(TemaInterfaz.EDITOR, TemaInterfaz.PELIGRO, 0.18);
        pane.setText("<html><body style='margin:0'>" + LectorGuia.html(markdown, Html.hex(TemaInterfaz.ACENTO),
                Html.hex(consejo), Html.hex(aviso)) + "</body></html>");
        pane.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null
                    && "https".equals(e.getURL().getProtocol())) {
                try {
                    Desktop.getDesktop().browse(e.getURL().toURI());
                } catch (Exception ex) {
                    avisar(false, "No pude abrir el navegador: " + e.getURL());
                }
            }
        });
        return pane;
    }

    private JComponent codigo(Guia.Bloque b, String texto) {
        JTextArea area = new JTextArea(texto);
        area.setEditable(false);
        // Sin ligaduras: quien copia a mano tiene que ver >= y no ≥.
        area.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 13));
        area.setBackground(TemaInterfaz.FONDO);
        area.setForeground(TemaInterfaz.TEXTO);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);

        String etiqueta = switch (b.tipo()) {
            case COMANDO -> "COMANDO";
            case TERMINAL -> b.nombre().isEmpty() ? "PÉGALO EN TU TERMINAL" : b.nombre().toUpperCase();
            case ARCHIVO -> "ARCHIVO  ·  " + b.nombre();
            default -> "";
        };
        JLabel tipo = new JLabel(etiqueta);
        tipo.setForeground(TemaInterfaz.TENUE);
        tipo.setFont(tipo.getFont().deriveFont(java.awt.Font.BOLD, 10.5f));
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        acciones.setOpaque(false);
        acciones.add(boton("Copiar", () -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(texto), null);
            avisar(true, "Copiado. " + (b.tipo() == Guia.Bloque.Tipo.TERMINAL
                    ? "Pégalo en tu Terminal (⌘V) y aprieta Enter." : ""));
        }));
        if (b.tipo() == Guia.Bloque.Tipo.COMANDO) {
            acciones.add(boton("Ejecutar en la consola ▶", () -> {
                if (datosSeguros()) {
                    anfitrion.ejecutar(texto);
                    avisar(true, "Corriendo en la consola de Códice, abajo en la ventana principal.");
                }
            }));
        } else if (b.tipo() == Guia.Bloque.Tipo.ARCHIVO) {
            acciones.add(boton("Crear en mi proyecto", () -> crearArchivo(b.nombre(), texto)));
        }
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        barra.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 8));
        barra.add(tipo, BorderLayout.WEST);
        barra.add(acciones, BorderLayout.EAST);

        JPanel tarjeta = new JPanel(new BorderLayout());
        tarjeta.setBackground(TemaInterfaz.ELEVADO);
        tarjeta.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        tarjeta.add(barra, BorderLayout.NORTH);
        tarjeta.add(area, BorderLayout.CENTER);
        return tarjeta;
    }

    private JButton boton(String texto, Runnable accion) {
        JButton b = new JButton(texto);
        b.putClientProperty("JButton.buttonType", "roundRect");
        b.setFocusable(false);
        b.setFont(b.getFont().deriveFont(11.5f));
        b.addActionListener(e -> accion.run());
        return b;
    }

    private void crearArchivo(String nombre, String texto) {
        Path carpeta = anfitrion.carpeta();
        if (carpeta == null) {
            avisar(false, "Primero abre la carpeta de tu proyecto (Archivo → Abrir carpeta).");
            return;
        }
        if (!datosSeguros()) {
            return;
        }
        Path destino = carpeta.resolve(nombre).normalize();
        if (!destino.startsWith(carpeta) || nombre.isBlank()) {
            avisar(false, "Ese nombre de archivo no es válido.");
            return;
        }
        if (Files.exists(destino)) {
            int r = JOptionPane.showConfirmDialog(frame, nombre + " ya existe en tu proyecto.\n¿Reemplazarlo?",
                    "Crear archivo", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r != JOptionPane.YES_OPTION) {
                return;
            }
        }
        try {
            ArchivoSeguro.escribir(destino, texto.endsWith("\n") ? texto : texto + "\n");
            anfitrion.abrir(destino);
            avisar(true, "Creado " + nombre + " y abierto en el editor.");
        } catch (IOException e) {
            avisar(false, "No pude crear " + nombre + ": " + e.getMessage());
        }
    }

    private void comprobarPaso() {
        if (guia == null || !datosSeguros()) {
            return;
        }
        String id = guia.id();
        int indice = paso;
        String comando = guia.completar(guia.pasos().get(indice).verificar(), avance.datos(id));
        Path carpeta = anfitrion.carpeta();
        comprobar.setEnabled(false);
        estado.setForeground(TemaInterfaz.TENUE);
        estado.setText("Comprobando…");
        new SwingWorker<Comprobador.Resultado, Void>() {
            @Override
            protected Comprobador.Resultado doInBackground() {
                return Comprobador.comprobar(comando, carpeta);
            }

            @Override
            protected void done() {
                comprobar.setEnabled(true);
                try {
                    Comprobador.Resultado r = get();
                    if (r.ok()) {
                        avance.marcar(id, indice, true);
                        guardar();
                        pasos.repaint();
                        guias.repaint();
                        avisar(true, "✓ ¡Bien! Este paso está listo.");
                    } else {
                        String detalle = r.salida().isBlank() ? "" : " " + r.salida().lines().findFirst().orElse("");
                        avisar(false, "✗ Todavía no." + (detalle.length() > 160 ? detalle.substring(0, 160) + "…"
                                : detalle) + (carpeta == null ? " (¿abriste la carpeta del proyecto?)" : ""));
                    }
                } catch (Exception e) {
                    avisar(false, "No pude comprobar: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void avisar(boolean bien, String texto) {
        estado.setForeground(bien ? TemaInterfaz.EXITO : TemaInterfaz.PELIGRO);
        estado.setText("<html>" + Html.escapar(texto) + "</html>");
    }

    private void guardar() {
        try {
            avance.guardar();
        } catch (IOException e) {
            // Sin disco: el avance vive mientras la ventana esté abierta.
        }
    }

    private void abrirCarpetaPropia() {
        Path carpeta = Biblioteca.carpetaPropia();
        try {
            Files.createDirectories(carpeta);
            Path ejemplo = carpeta.resolve("LEEME.md");
            if (!Files.exists(ejemplo)) {
                ArchivoSeguro.escribir(ejemplo, PLANTILLA);
            }
            anfitrion.abrir(ejemplo);
            avisar(true, "Tus guías van en " + carpeta + ". Al volver a abrir Guías aparecen en la lista.");
        } catch (IOException e) {
            avisar(false, "No pude preparar la carpeta: " + e.getMessage());
        }
    }

    private static final String PLANTILLA = """
            ---
            id: mi-guia
            titulo: Mi primera guía
            para: Mi equipo
            nivel: Principiante
            minutos: 10
            resumen: Explica en una línea qué se aprende.
            variable: proyecto = mi-proyecto | Ayuda corta para este dato
            ---
            ## Primer paso
            Escribe en Markdown: **negrita**, `código`, listas con «- » y consejos con «> ».

            ```comando
            echo "Hola desde {{proyecto}}"
            ```

            ```verificar
            true
            ```

            ## Segundo paso
            Los bloques ```archivo nombre.txt``` crean archivos en el proyecto y los ```terminal``` solo se copian.
            """;

    // ---------------------------------------------------------------- celdas

    private JComponent tarjeta(Guia g, boolean marcada) {
        int hechos = avance.cuantos(g.id());
        int total = g.pasos().size();
        JPanel celda = new JPanel(new BorderLayout(0, 4)) {
            @Override
            protected void paintComponent(Graphics gr) {
                super.paintComponent(gr);
                Graphics2D g2 = (Graphics2D) gr.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int x = 14;
                int y = getHeight() - 12;
                int ancho = getWidth() - 28;
                g2.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(TemaInterfaz.LINEA);
                g2.drawLine(x, y, x + ancho, y);
                if (hechos > 0) {
                    g2.setColor(hechos >= total ? TemaInterfaz.EXITO : TemaInterfaz.ACENTO);
                    g2.drawLine(x, y, x + Math.max(4, ancho * hechos / Math.max(1, total)), y);
                }
                g2.dispose();
            }
        };
        celda.setOpaque(true);
        celda.setBackground(marcada ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(10, 14, 22, 14));
        JLabel nombre = new JLabel("<html><body style='width:220px'><b>" + Html.escapar(g.titulo()) + "</b></body></html>");
        nombre.setForeground(TemaInterfaz.TEXTO);
        JLabel meta = new JLabel(String.join("  ·  ", List.of(g.nivel(), g.minutos() + " min",
                hechos >= total && total > 0 ? "✓ completa" : hechos + " de " + total + " pasos")));
        meta.setForeground(TemaInterfaz.TENUE);
        meta.setFont(meta.getFont().deriveFont(11f));
        celda.add(nombre, BorderLayout.CENTER);
        celda.add(meta, BorderLayout.SOUTH);
        return celda;
    }

    private JComponent filaPaso(int indice, boolean marcado) {
        boolean hecho = guia != null && avance.hecho(guia.id(), indice);
        JPanel celda = new JPanel(new BorderLayout(8, 0));
        celda.setOpaque(true);
        celda.setBackground(marcado ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 10));
        JLabel marca = new JLabel(hecho ? "✓" : String.valueOf(indice + 1), SwingConstants.CENTER);
        marca.setPreferredSize(new Dimension(20, 20));
        marca.setForeground(hecho ? TemaInterfaz.EXITO : TemaInterfaz.TENUE);
        marca.setFont(marca.getFont().deriveFont(java.awt.Font.BOLD, 11f));
        String nombre = guia == null ? "" : guia.pasos().get(indice).titulo();
        JLabel texto = new JLabel(nombre);
        texto.setForeground(hecho && !marcado ? TemaInterfaz.TENUE : TemaInterfaz.TEXTO);
        celda.add(marca, BorderLayout.WEST);
        celda.add(texto, BorderLayout.CENTER);
        return celda;
    }

    private static Color mezclar(Color base, Color tinte, double cuanto) {
        return new Color((int) (base.getRed() + (tinte.getRed() - base.getRed()) * cuanto),
                (int) (base.getGreen() + (tinte.getGreen() - base.getGreen()) * cuanto),
                (int) (base.getBlue() + (tinte.getBlue() - base.getBlue()) * cuanto));
    }

    /** Texto HTML que se ajusta al ancho disponible y crece hacia abajo (JEditorPane no lo hace solo). */
    private static final class Prosa extends JEditorPane {
        Prosa() {
            super("text/html", "");
        }

        @Override
        public Dimension getPreferredSize() {
            java.awt.Container padre = getParent();
            if (padre != null && padre.getWidth() > 0) {
                Insets m = padre.getInsets();
                int ancho = Math.max(200, padre.getWidth() - m.left - m.right);
                setSize(ancho, Short.MAX_VALUE);
                return new Dimension(ancho, super.getPreferredSize().height);
            }
            return super.getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    /** Un panel que se estira a lo ancho del scroll y crece hacia abajo: el texto se ajusta al ancho. */
    private static final class Lamina extends JPanel implements Scrollable {
        @Override
        public void setBounds(int x, int y, int ancho, int alto) {
            boolean otroAncho = ancho != getWidth();
            super.setBounds(x, y, ancho, alto);
            if (otroAncho) {
                // Con el ancho nuevo, los textos se vuelven a medir para ajustar su alto.
                for (Component hijo : getComponents()) {
                    hijo.invalidate();
                }
                SwingUtilities.invokeLater(this::revalidate);
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle r, int orientacion, int direccion) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle r, int orientacion, int direccion) {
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
