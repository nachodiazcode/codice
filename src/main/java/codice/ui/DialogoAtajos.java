package codice.ui;

import codice.Atajos;
import codice.Teclado;
import codice.TemaInterfaz;
import codice.editor.BusquedaDifusa;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

/**
 * Atajos y comandos propios en una sola ventana. Doble clic en una fila cambia su tecla.
 * Cada cambio se guarda al momento.
 */
final class DialogoAtajos {
    /** Una fila: un comando de Códice o uno propio. */
    private record Fila(Teclado.Orden orden, Teclado.Propio propio, KeyStroke tecla, boolean cambiado) {
        String nombre() {
            return orden != null ? orden.nombre().replace("…", "") : propio.nombre();
        }

        String id() {
            return orden != null ? orden.id() : propio.id();
        }
    }

    private final JDialog dialogo;
    private final Teclado teclado;
    private final List<Teclado.Orden> ordenes;
    private final Runnable alCambiar;
    private final DefaultListModel<Fila> modelo = new DefaultListModel<>();
    private final JList<Fila> lista = new JList<>(modelo);
    private final JTextField filtro = new JTextField();
    private final JButton cambiar = new JButton("Cambiar tecla…");
    private final JButton quitar = new JButton("Quitar tecla");
    private final JButton restablecer = new JButton("De fábrica");
    private final JButton editar = new JButton("Editar…");
    private final JButton borrar = new JButton("Borrar");

    private DialogoAtajos(Frame frame, Teclado teclado, List<Teclado.Orden> ordenes, Runnable alCambiar) {
        this.dialogo = new JDialog(frame, "Atajos y mis comandos", true);
        this.teclado = teclado;
        this.ordenes = ordenes;
        this.alCambiar = alCambiar;
    }

    static void mostrar(Frame frame, Teclado teclado, List<Teclado.Orden> ordenes, Runnable alCambiar) {
        new DialogoAtajos(frame, teclado, ordenes, alCambiar).abrir(frame);
    }

    private void abrir(Frame frame) {
        filtro.putClientProperty("JTextField.placeholderText", "Buscar comando o tecla, por ejemplo «línea» o «"
                + Atajos.texto(KeyEvent.VK_Z, false) + "»");
        filtro.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                llenar();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                llenar();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
        filtro.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN && modelo.size() > 0) {
                    lista.requestFocusInWindow();
                    lista.setSelectedIndex(0);
                }
            }
        });

        lista.setBackground(TemaInterfaz.EDITOR);
        lista.setForeground(TemaInterfaz.TEXTO);
        lista.setFixedCellHeight(28);
        lista.setCellRenderer((list, fila, index, selected, focus) -> {
            JPanel celda = new JPanel(new BorderLayout(12, 0));
            celda.setOpaque(true);
            celda.setBackground(selected ? TemaInterfaz.MARCA : TemaInterfaz.EDITOR);
            celda.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 12));
            JLabel nombre = new JLabel(fila.propio() != null ? fila.nombre() + "   · mío" : fila.nombre());
            nombre.setForeground(TemaInterfaz.TEXTO);
            JLabel tecla = new JLabel(fila.tecla() == null ? "—" : Atajos.texto(fila.tecla()), SwingConstants.RIGHT);
            tecla.setForeground(fila.cambiado() ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
            if (fila.cambiado()) {
                tecla.setFont(tecla.getFont().deriveFont(Font.BOLD));
            }
            celda.add(nombre, BorderLayout.CENTER);
            celda.add(tecla, BorderLayout.EAST);
            return celda;
        });
        lista.addListSelectionListener(e -> botones());
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && lista.getSelectedValue() != null) {
                    cambiarTecla();
                }
            }
        });
        lista.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && lista.getSelectedValue() != null) {
                    cambiarTecla();
                    e.consume();
                }
            }
        });

        cambiar.addActionListener(e -> cambiarTecla());
        quitar.addActionListener(e -> ponerTecla(lista.getSelectedValue(), null));
        restablecer.addActionListener(e -> {
            Fila fila = lista.getSelectedValue();
            if (fila != null && fila.orden() != null) {
                teclado.restablecer(fila.orden());
                listo(fila.id());
            }
        });
        editar.addActionListener(e -> {
            Fila fila = lista.getSelectedValue();
            if (fila != null && fila.propio() != null) {
                editarPropio(fila.propio());
            }
        });
        borrar.addActionListener(e -> {
            Fila fila = lista.getSelectedValue();
            if (fila != null && fila.propio() != null && JOptionPane.showConfirmDialog(dialogo,
                    "¿Borrar «" + fila.nombre() + "»?", "Códice", JOptionPane.OK_CANCEL_OPTION)
                    == JOptionPane.OK_OPTION) {
                teclado.quitarPropio(fila.propio().nombre());
                listo(null);
            }
        });
        JButton agregar = new JButton("Agregar mi comando…");
        agregar.addActionListener(e -> editarPropio(null));
        JButton todo = new JButton("Todo de fábrica");
        todo.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(dialogo,
                    "Las teclas vuelven a ser las de fábrica. Tus comandos propios se quedan. ¿Seguir?",
                    "Códice", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                teclado.restablecerTodo(ordenes);
                listo(null);
            }
        });
        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> dialogo.dispose());

        JLabel ayuda = new JLabel("<html>Doble clic o Enter en una fila para cambiar su tecla. "
                + "Tus comandos corren en la consola, en la carpeta del proyecto.</html>");
        ayuda.setForeground(TemaInterfaz.TENUE);

        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);
        norte.add(filtro, BorderLayout.NORTH);
        norte.add(ayuda, BorderLayout.SOUTH);

        JScrollPane scroll = new JScrollPane(lista);
        scroll.setPreferredSize(new Dimension(560, 380));
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, TemaInterfaz.LINEA));
        scroll.getViewport().setBackground(TemaInterfaz.EDITOR);

        JPanel fila1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fila1.setOpaque(false);
        fila1.add(cambiar);
        fila1.add(quitar);
        fila1.add(restablecer);
        fila1.add(editar);
        fila1.add(borrar);
        JPanel fila2 = new JPanel(new BorderLayout());
        fila2.setOpaque(false);
        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        izquierda.setOpaque(false);
        izquierda.add(agregar);
        izquierda.add(todo);
        fila2.add(izquierda, BorderLayout.WEST);
        fila2.add(cerrar, BorderLayout.EAST);
        JPanel sur = new JPanel(new BorderLayout(0, 8));
        sur.setOpaque(false);
        sur.add(fila1, BorderLayout.NORTH);
        sur.add(fila2, BorderLayout.SOUTH);

        JPanel raiz = new JPanel(new BorderLayout(0, 10));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        raiz.add(norte, BorderLayout.NORTH);
        raiz.add(scroll, BorderLayout.CENTER);
        raiz.add(sur, BorderLayout.SOUTH);

        llenar();
        dialogo.setContentPane(raiz);
        dialogo.getRootPane().registerKeyboardAction(e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialogo.pack();
        dialogo.setLocationRelativeTo(frame);
        dialogo.setVisible(true);
    }

    private void llenar() {
        Fila elegida = lista.getSelectedValue();
        String q = filtro.getText().trim();
        modelo.clear();
        for (Fila fila : filas()) {
            if (coincide(fila, q)) {
                modelo.addElement(fila);
            }
        }
        if (elegida != null) {
            seleccionar(elegida.id());
        }
        botones();
    }

    private List<Fila> filas() {
        List<Fila> salida = new ArrayList<>();
        for (Teclado.Propio propio : teclado.propios()) {
            salida.add(new Fila(null, propio, propio.tecla(), propio.tecla() != null));
        }
        for (Teclado.Orden orden : ordenes) {
            salida.add(new Fila(orden, null, teclado.tecla(orden), teclado.cambiado(orden)));
        }
        return salida;
    }

    static boolean coincide(String nombre, KeyStroke tecla, String q) {
        if (q.isEmpty()) {
            return true;
        }
        String atajo = tecla == null ? "" : Atajos.texto(tecla).toLowerCase(Locale.ROOT);
        String bajo = q.toLowerCase(Locale.ROOT);
        return BusquedaDifusa.puntaje(nombre, q) > 0 || (!atajo.isEmpty() && atajo.contains(bajo));
    }

    private static boolean coincide(Fila fila, String q) {
        return coincide(fila.nombre(), fila.tecla(), q);
    }

    private void seleccionar(String id) {
        for (int i = 0; i < modelo.size(); i++) {
            if (modelo.get(i).id().equals(id)) {
                lista.setSelectedIndex(i);
                lista.ensureIndexIsVisible(i);
                return;
            }
        }
    }

    private void botones() {
        Fila fila = lista.getSelectedValue();
        boolean hay = fila != null;
        boolean mio = hay && fila.propio() != null;
        cambiar.setEnabled(hay);
        quitar.setEnabled(hay && fila.tecla() != null);
        restablecer.setEnabled(hay && !mio && fila.cambiado());
        editar.setEnabled(mio);
        borrar.setEnabled(mio);
    }

    private void cambiarTecla() {
        Fila fila = lista.getSelectedValue();
        if (fila == null) {
            return;
        }
        KeyStroke nueva = capturar(dialogo, fila.nombre());
        if (nueva != null) {
            ponerTecla(fila, nueva);
        }
    }

    /** Pone la tecla. Si otro la usa, pregunta y se la quita al otro. */
    private void ponerTecla(Fila fila, KeyStroke tecla) {
        if (fila == null) {
            return;
        }
        String otro = teclado.quienUsa(tecla, ordenes, fila.id());
        if (otro != null) {
            String nombreOtro = nombreDe(otro);
            int r = JOptionPane.showConfirmDialog(dialogo,
                    Atajos.texto(tecla) + " ya es «" + nombreOtro + "». ¿Pasárselo a «" + fila.nombre() + "»?",
                    "Tecla ocupada", JOptionPane.OK_CANCEL_OPTION);
            if (r != JOptionPane.OK_OPTION) {
                return;
            }
            quitarDe(otro);
        }
        if (fila.orden() != null) {
            teclado.cambiar(fila.orden(), tecla);
        } else {
            Teclado.Propio p = fila.propio();
            teclado.guardarPropio(p.nombre(), new Teclado.Propio(p.nombre(), p.comando(), tecla));
        }
        listo(fila.id());
    }

    private void quitarDe(String id) {
        for (Teclado.Orden orden : ordenes) {
            if (orden.id().equals(id)) {
                teclado.cambiar(orden, null);
                return;
            }
        }
        for (Teclado.Propio p : teclado.propios()) {
            if (p.id().equals(id)) {
                teclado.guardarPropio(p.nombre(), new Teclado.Propio(p.nombre(), p.comando(), null));
                return;
            }
        }
    }

    private String nombreDe(String id) {
        for (Fila fila : filas()) {
            if (fila.id().equals(id)) {
                return fila.nombre();
            }
        }
        return id;
    }

    private void listo(String seleccion) {
        alCambiar.run();
        llenar();
        if (seleccion != null) {
            seleccionar(seleccion);
        }
    }

    private void editarPropio(Teclado.Propio actual) {
        JTextField nombre = new JTextField(actual == null ? "" : actual.nombre(), 28);
        nombre.putClientProperty("JTextField.placeholderText", "Servidor de desarrollo");
        JTextField comando = new JTextField(actual == null ? "" : actual.comando(), 28);
        comando.putClientProperty("JTextField.placeholderText", "npm run dev");
        KeyStroke[] tecla = {actual == null ? null : actual.tecla()};
        JButton elegir = new JButton(tecla[0] == null ? "Elegir tecla… (opcional)" : Atajos.texto(tecla[0]));
        elegir.addActionListener(e -> {
            KeyStroke t = capturar(dialogo, nombre.getText().isBlank() ? "tu comando" : nombre.getText().trim());
            if (t != null) {
                tecla[0] = t;
                elegir.setText(Atajos.texto(t));
            }
        });
        JLabel nota = new JLabel("<html>Corre en la consola, en la carpeta del proyecto. "
                + "Escribe {archivo} para usar el archivo abierto, por ejemplo: python3 {archivo}</html>");
        nota.setForeground(TemaInterfaz.TENUE);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.gridx = 0;
        c.gridy = 0;
        panel.add(new JLabel("Nombre"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(nombre, c);
        c.gridx = 0;
        c.gridy = 1;
        c.fill = GridBagConstraints.NONE;
        panel.add(new JLabel("Comando"), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(comando, c);
        c.gridx = 0;
        c.gridy = 2;
        c.fill = GridBagConstraints.NONE;
        panel.add(new JLabel("Tecla"), c);
        c.gridx = 1;
        panel.add(elegir, c);
        c.gridx = 0;
        c.gridy = 3;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        nota.setPreferredSize(new Dimension(380, 40));
        panel.add(nota, c);

        while (true) {
            int r = JOptionPane.showConfirmDialog(dialogo, panel,
                    actual == null ? "Agregar mi comando" : "Editar mi comando",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (r != JOptionPane.OK_OPTION) {
                return;
            }
            String n = nombre.getText().trim();
            String k = comando.getText().trim();
            String problema = null;
            if (n.isEmpty() || k.isEmpty()) {
                problema = "Falta el nombre o el comando.";
            } else if (teclado.propio(n) != null && (actual == null || !actual.nombre().equalsIgnoreCase(n))) {
                problema = "Ya tienes un comando que se llama «" + n + "».";
            }
            if (problema != null) {
                JOptionPane.showMessageDialog(dialogo, problema, "Códice", JOptionPane.WARNING_MESSAGE);
                continue;
            }
            String id = new Teclado.Propio(n, k, null).id();
            String otro = teclado.quienUsa(tecla[0], ordenes, actual == null ? id : actual.id());
            if (otro != null) {
                int q = JOptionPane.showConfirmDialog(dialogo,
                        Atajos.texto(tecla[0]) + " ya es «" + nombreDe(otro) + "». ¿Pasárselo a «" + n + "»?",
                        "Tecla ocupada", JOptionPane.OK_CANCEL_OPTION);
                if (q != JOptionPane.OK_OPTION) {
                    continue;
                }
                quitarDe(otro);
            }
            teclado.guardarPropio(actual == null ? null : actual.nombre(), new Teclado.Propio(n, k, tecla[0]));
            listo(id);
            return;
        }
    }

    /** Ventanita que espera una combinación. Esc cancela. */
    static KeyStroke capturar(Window dueno, String para) {
        JDialog d = new JDialog(dueno, "Nueva tecla", java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JLabel texto = new JLabel("<html><div style='text-align:center'>Presiona la combinación para<br><b>"
                + para.replace("<", "&lt;") + "</b><br><br>Esc para cancelar</div></html>", SwingConstants.CENTER);
        texto.setForeground(TemaInterfaz.TEXTO);
        texto.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        JLabel aviso = new JLabel(" ", SwingConstants.CENTER);
        aviso.setForeground(TemaInterfaz.ACENTO);
        aviso.setBorder(BorderFactory.createEmptyBorder(0, 10, 14, 10));
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.add(texto, BorderLayout.CENTER);
        raiz.add(aviso, BorderLayout.SOUTH);
        raiz.setFocusable(true);
        raiz.setFocusTraversalKeysEnabled(false);
        KeyStroke[] elegida = new KeyStroke[1];
        raiz.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                e.consume();
                int codigo = e.getKeyCode();
                if (codigo == KeyEvent.VK_SHIFT || codigo == KeyEvent.VK_CONTROL || codigo == KeyEvent.VK_ALT
                        || codigo == KeyEvent.VK_META || codigo == KeyEvent.VK_ALT_GRAPH
                        || codigo == KeyEvent.VK_UNDEFINED) {
                    return;
                }
                int mods = e.getModifiersEx();
                if (codigo == KeyEvent.VK_ESCAPE && mods == 0) {
                    d.dispose();
                    return;
                }
                KeyStroke tecla = KeyStroke.getKeyStroke(codigo, mods);
                if (!sirve(tecla)) {
                    aviso.setText("Suma ⌘, ⌃ o ⌥ para no pisar lo que escribes.");
                    return;
                }
                elegida[0] = tecla;
                d.dispose();
            }
        });
        d.setContentPane(raiz);
        d.pack();
        d.setLocationRelativeTo(dueno);
        javax.swing.SwingUtilities.invokeLater(raiz::requestFocusInWindow);
        d.setVisible(true);
        return elegida[0];
    }

    /** Una letra suelta rompería la escritura: hace falta un modificador, salvo F1–F24. */
    static boolean sirve(KeyStroke tecla) {
        int mods = tecla.getModifiers();
        int codigo = tecla.getKeyCode();
        boolean funcion = codigo >= KeyEvent.VK_F1 && codigo <= KeyEvent.VK_F12
                || codigo >= KeyEvent.VK_F13 && codigo <= KeyEvent.VK_F24;
        boolean fuerte = (mods & (KeyEvent.META_DOWN_MASK | KeyEvent.CTRL_DOWN_MASK | KeyEvent.ALT_DOWN_MASK)) != 0;
        return funcion || fuerte;
    }
}
