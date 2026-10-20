package codice.ui;

import codice.TemaInterfaz;
import codice.editor.BusquedaDifusa;
import codice.editor.IndiceSimbolos;
import codice.editor.Simbolos;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;

/** Paleta flotante: archivos, comandos con «>» e ir a una línea con «:». */
final class Paleta {
    interface Host {
        List<Path> archivos();

        Path carpeta();

        void abrir(Path ruta);

        void irALinea(int linea);

        List<Comando> comandos();

        /** Símbolos del archivo que se está editando («@»). */
        default List<Simbolos.Simbolo> simbolosActivos() {
            return List.of();
        }

        /** Símbolos de todo el proyecto («#»). */
        default List<IndiceSimbolos.Ubicacion> simbolosProyecto(String consulta) {
            return List.of();
        }

        /** Dónde se define ese nombre, ya sea aquí o en otro archivo («=»). */
        default List<IndiceSimbolos.Ubicacion> definiciones(String nombre) {
            return List.of();
        }

        /** Abre el archivo y lleva el cursor a esa línea (empezando en 1). */
        default void abrirEn(Path ruta, int linea) {
        }
    }

    record Comando(String nombre, String atajo, Runnable accion) {
        Comando(String nombre, Runnable accion) {
            this(nombre, "", accion);
        }

        Comando(String nombre, javax.swing.KeyStroke tecla, Runnable accion) {
            this(nombre, codice.Atajos.texto(tecla), accion);
        }
    }

    private record Entrada(String titulo, String detalle, Runnable accion) {
    }

    private Paleta() {
    }

    static void mostrar(Frame frame, Host host, String inicial) {
        JDialog dialogo = new JDialog(frame, true);
        dialogo.setUndecorated(true);
        JTextField campo = new JTextField(inicial == null ? "" : inicial);
        campo.setFont(TemaInterfaz.fuenteMono(15));
        campo.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        campo.setBackground(TemaInterfaz.ELEVADO);
        campo.setForeground(TemaInterfaz.TEXTO);
        campo.setCaretColor(TemaInterfaz.TEXTO);
        DefaultListModel<Entrada> modelo = new DefaultListModel<>();
        JList<Entrada> lista = new JList<>(modelo);
        lista.setBackground(TemaInterfaz.FONDO);
        lista.setForeground(TemaInterfaz.TEXTO);
        lista.setSelectionBackground(TemaInterfaz.MARCA);
        lista.setSelectionForeground(TemaInterfaz.TEXTO);
        lista.setFixedCellHeight(32);
        lista.setCellRenderer(new Render());
        Runnable llenar = () -> llenar(campo.getText(), host, modelo, lista);
        campo.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                llenar.run();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                llenar.run();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                llenar.run();
            }
        });
        Runnable elegir = () -> {
            Entrada entrada = lista.getSelectedValue();
            if (entrada == null && modelo.getSize() == 1) {
                entrada = modelo.getElementAt(0);
            }
            if (entrada == null) {
                return;
            }
            dialogo.dispose();
            entrada.accion.run();
        };
        campo.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int indice = lista.getSelectedIndex();
                if (e.getKeyCode() == KeyEvent.VK_DOWN) {
                    mover(lista, modelo, 1);
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_UP) {
                    mover(lista, modelo, -1);
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    elegir.run();
                    e.consume();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    dialogo.dispose();
                    e.consume();
                } else if (indice < 0 && modelo.getSize() > 0) {
                    lista.setSelectedIndex(0);
                }
            }
        });
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    elegir.run();
                }
            }
        });
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(TemaInterfaz.FONDO);
        JPanel contenido = new JPanel(new BorderLayout(0, 8));
        contenido.setBackground(TemaInterfaz.FONDO);
        contenido.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(TemaInterfaz.ACENTO),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        contenido.add(campo, BorderLayout.NORTH);
        contenido.add(scroll, BorderLayout.CENTER);
        dialogo.setContentPane(contenido);
        dialogo.setSize(560, 380);
        dialogo.setLocation(frame.getX() + Math.max(0, (frame.getWidth() - 560) / 2),
                frame.getY() + Math.max(36, frame.getHeight() / 8));
        llenar.run();
        dialogo.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                campo.requestFocusInWindow();
                campo.setCaretPosition(campo.getText().length());
            }
        });
        SwingUtilities.invokeLater(campo::requestFocusInWindow);
        dialogo.setVisible(true);
    }

    private static void llenar(String texto, Host host, DefaultListModel<Entrada> modelo, JList<Entrada> lista) {
        modelo.clear();
        String consulta = texto == null ? "" : texto;
        if (consulta.startsWith(">")) {
            String q = consulta.substring(1).trim();
            for (Comando comando : host.comandos()) {
                if (q.isEmpty() || BusquedaDifusa.puntaje(comando.nombre(), q) > 0) {
                    modelo.addElement(new Entrada(comando.nombre(),
                            comando.atajo().isEmpty() ? "comando" : comando.atajo(), comando.accion()));
                }
            }
        } else if (consulta.startsWith("@")) {
            simbolosDelArchivo(consulta.substring(1).trim(), host, modelo);
        } else if (consulta.startsWith("#")) {
            simbolosDelProyecto(consulta.substring(1).trim(), host, modelo);
        } else if (consulta.startsWith("=")) {
            definiciones(consulta.substring(1).trim(), host, modelo);
        } else if (consulta.startsWith(":")) {
            String numero = consulta.substring(1).trim();
            if (numero.matches("\\d{1,7}")) {
                int linea = Integer.parseInt(numero);
                modelo.addElement(new Entrada("Ir a la línea " + linea, "", () -> host.irALinea(linea)));
            } else {
                modelo.addElement(new Entrada("Escribe el número de línea", "", () -> {
                }));
            }
        } else if (host.carpeta() == null) {
            modelo.addElement(new Entrada("Abre una carpeta para buscar archivos", ">", () -> {
            }));
        } else {
            for (BusquedaDifusa.Coincidencia c : BusquedaDifusa.mejores(host.archivos(), host.carpeta(), consulta, 60)) {
                String nombre = c.ruta().getFileName().toString();
                String detalle = c.etiqueta();
                int barra = detalle.lastIndexOf('/');
                if (barra >= 0) {
                    detalle = detalle.substring(0, barra);
                } else {
                    detalle = "";
                }
                Path ruta = c.ruta();
                modelo.addElement(new Entrada(nombre, detalle, () -> host.abrir(ruta)));
            }
        }
        if (!modelo.isEmpty()) {
            lista.setSelectedIndex(0);
        }
    }

    private static void simbolosDelArchivo(String q, Host host, DefaultListModel<Entrada> modelo) {
        record Puntuado(Simbolos.Simbolo simbolo, int puntaje) {
        }
        List<Puntuado> encontrados = new ArrayList<>();
        for (Simbolos.Simbolo s : host.simbolosActivos()) {
            int puntaje = BusquedaDifusa.puntaje(s.nombre(), q);
            if (puntaje > 0) {
                encontrados.add(new Puntuado(s, puntaje));
            }
        }
        if (!q.isEmpty()) {
            encontrados.sort(java.util.Comparator.comparingInt(Puntuado::puntaje).reversed()
                    .thenComparingInt(p -> p.simbolo().linea()));
        }
        for (Puntuado p : encontrados.subList(0, Math.min(encontrados.size(), 200))) {
            Simbolos.Simbolo s = p.simbolo();
            String sangria = q.isEmpty() ? "  ".repeat(Math.min(s.nivel(), 6)) : "";
            modelo.addElement(new Entrada(sangria + s.nombre(), s.tipo() + " · línea " + (s.linea() + 1),
                    () -> host.irALinea(s.linea() + 1)));
        }
        if (modelo.isEmpty()) {
            modelo.addElement(new Entrada(q.isEmpty() ? "Este archivo no tiene símbolos que reconozca"
                    : "Ningún símbolo se parece a «" + q + "»", "@", () -> {
            }));
        }
    }

    private static void simbolosDelProyecto(String q, Host host, DefaultListModel<Entrada> modelo) {
        if (host.carpeta() == null) {
            modelo.addElement(new Entrada("Abre una carpeta para buscar símbolos", ">", () -> {
            }));
            return;
        }
        if (q.isEmpty()) {
            modelo.addElement(new Entrada("Escribe el nombre de una clase, función o método", "#", () -> {
            }));
            return;
        }
        ubicaciones(host.simbolosProyecto(q), host, modelo, "Ningún símbolo del proyecto se parece a «" + q + "»");
    }

    private static void definiciones(String nombre, Host host, DefaultListModel<Entrada> modelo) {
        ubicaciones(host.definiciones(nombre), host, modelo, "No encuentro la definición de «" + nombre + "»");
    }

    private static void ubicaciones(List<IndiceSimbolos.Ubicacion> lista, Host host, DefaultListModel<Entrada> modelo,
                                    String vacio) {
        for (IndiceSimbolos.Ubicacion u : lista) {
            String donde = host.carpeta() != null && u.ruta().startsWith(host.carpeta())
                    ? host.carpeta().relativize(u.ruta()).toString().replace('\\', '/')
                    : u.ruta().toString();
            modelo.addElement(new Entrada(u.simbolo().nombre(),
                    u.simbolo().tipo() + " · " + donde + ":" + (u.simbolo().linea() + 1),
                    () -> host.abrirEn(u.ruta(), u.simbolo().linea() + 1)));
        }
        if (modelo.isEmpty()) {
            modelo.addElement(new Entrada(vacio, "", () -> {
            }));
        }
    }

    private static void mover(JList<Entrada> lista, DefaultListModel<Entrada> modelo, int delta) {
        if (modelo.isEmpty()) {
            return;
        }
        int indice = lista.getSelectedIndex();
        if (indice < 0) {
            indice = 0;
        } else {
            indice = Math.max(0, Math.min(modelo.getSize() - 1, indice + delta));
        }
        lista.setSelectedIndex(indice);
        lista.ensureIndexIsVisible(indice);
    }

    private static final class Render extends JPanel implements ListCellRenderer<Entrada> {
        private final JLabel titulo = new JLabel();
        private final JLabel detalle = new JLabel();

        Render() {
            super(new BorderLayout(12, 0));
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            titulo.setForeground(TemaInterfaz.TEXTO);
            detalle.setForeground(TemaInterfaz.TENUE);
            detalle.setHorizontalAlignment(JLabel.RIGHT);
            add(titulo, BorderLayout.CENTER);
            add(detalle, BorderLayout.EAST);
            setOpaque(true);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Entrada> list, Entrada value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            titulo.setText(value == null ? "" : value.titulo);
            detalle.setText(value == null ? "" : value.detalle);
            Color fondo = isSelected ? TemaInterfaz.MARCA : TemaInterfaz.FONDO;
            setBackground(fondo);
            titulo.setForeground(TemaInterfaz.TEXTO);
            detalle.setForeground(TemaInterfaz.TENUE);
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            d.height = 32;
            return d;
        }
    }
}
