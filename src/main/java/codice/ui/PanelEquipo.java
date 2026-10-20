package codice.ui;

import codice.comun.Html;
import codice.TemaInterfaz;
import codice.pizarra.Pizarra;
import codice.tema.Paleta;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ButtonGroup;
import javax.swing.SwingUtilities;

/**
 * El panel derecho del equipo: activar la pizarra, los mensajes del equipo y los avisos.
 * Se oculta y se muestra con el ícono de la barra de actividades o con la campanita.
 */
final class PanelEquipo extends JPanel {
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final ServicioPizarra servicio;
    private final Notificaciones notificaciones;
    private final Runnable abrirPizarra;
    private final Runnable cerrar;
    private final CardLayout cartas = new CardLayout();
    private final JPanel cuerpo = new JPanel(cartas);
    private final JLabel estadoPizarra = new JLabel();
    private final JButton activar = new JButton("Activar pizarra");
    private final JButton abrir = new JButton("Abrir pizarra");
    private final JButton sincronizar = new JButton("Sincronizar");
    private final DefaultListModel<Pizarra.Mensaje> mensajes = new DefaultListModel<>();
    private final JList<Pizarra.Mensaje> listaMensajes = new JList<>(mensajes);
    private final DefaultListModel<Notificaciones.Nota> avisos = new DefaultListModel<>();
    private final JList<Notificaciones.Nota> listaAvisos = new JList<>(avisos);
    private final JTextField escribir = new JTextField();
    private final JToggleButton pestanaMensajes = new JToggleButton("Mensajes");
    private final JToggleButton pestanaAvisos = new JToggleButton("Avisos");

    PanelEquipo(ServicioPizarra servicio, Notificaciones notificaciones, Runnable abrirPizarra, Runnable cerrar) {
        super(new BorderLayout());
        this.servicio = servicio;
        this.notificaciones = notificaciones;
        this.abrirPizarra = abrirPizarra;
        this.cerrar = cerrar;
        setPreferredSize(new Dimension(300, 0));
        armar();
        servicio.alCambiar(this::recargar);
        notificaciones.alCambiar(this::recargarAvisos);
        recargar();
        recargarAvisos();
    }

    /** Muestra «Mensajes» o «Avisos». */
    void mostrar(String cual) {
        boolean esAvisos = "avisos".equals(cual);
        (esAvisos ? pestanaAvisos : pestanaMensajes).setSelected(true);
        cartas.show(cuerpo, esAvisos ? "avisos" : "mensajes");
        if (esAvisos) {
            notificaciones.leidas();
        } else {
            SwingUtilities.invokeLater(escribir::requestFocusInWindow);
        }
    }

    private void armar() {
        JLabel titulo = new JLabel("Equipo");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13f));
        JButton cerrarBoton = new JButton("×");
        cerrarBoton.putClientProperty("JButton.buttonType", "borderless");
        cerrarBoton.setContentAreaFilled(false);
        cerrarBoton.setToolTipText("Ocultar panel (⌘⇧E)");
        cerrarBoton.addActionListener(e -> cerrar.run());
        JPanel cabeza = new JPanel(new BorderLayout());
        cabeza.setOpaque(false);
        cabeza.setBorder(BorderFactory.createEmptyBorder(8, 14, 4, 6));
        cabeza.add(titulo, BorderLayout.CENTER);
        cabeza.add(cerrarBoton, BorderLayout.EAST);

        // Tarjeta de la pizarra: activar, o abrir y sincronizar.
        estadoPizarra.setFont(estadoPizarra.getFont().deriveFont(11.5f));
        activar.addActionListener(e -> {
            servicio.activar();
            abrirPizarra.run();
        });
        abrir.addActionListener(e -> abrirPizarra.run());
        sincronizar.addActionListener(e -> servicio.sincronizar());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        botones.setOpaque(false);
        botones.add(activar);
        botones.add(abrir);
        botones.add(javax.swing.Box.createHorizontalStrut(6));
        botones.add(sincronizar);
        JPanel tarjeta = new JPanel(new BorderLayout(0, 8));
        tarjeta.setOpaque(false);
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(6, 14, 12, 14)));
        tarjeta.add(estadoPizarra, BorderLayout.CENTER);
        tarjeta.add(botones, BorderLayout.SOUTH);

        ButtonGroup grupo = new ButtonGroup();
        for (JToggleButton b : new JToggleButton[] {pestanaMensajes, pestanaAvisos}) {
            b.putClientProperty("JButton.buttonType", "tab");
            b.setFocusable(false);
            grupo.add(b);
        }
        pestanaMensajes.addActionListener(e -> mostrar("mensajes"));
        pestanaAvisos.addActionListener(e -> mostrar("avisos"));
        pestanaMensajes.setSelected(true);
        JPanel pestanas = new JPanel(new java.awt.GridLayout(1, 2));
        pestanas.setOpaque(false);
        pestanas.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        pestanas.add(pestanaMensajes);
        pestanas.add(pestanaAvisos);

        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(cabeza, BorderLayout.NORTH);
        arriba.add(tarjeta, BorderLayout.CENTER);
        arriba.add(pestanas, BorderLayout.SOUTH);

        // Mensajes: la conversación y la caja para escribir.
        listaMensajes.setCellRenderer((l, m, i, sel, foco) -> burbuja(m));
        listaMensajes.setFocusable(false);
        escribir.putClientProperty("JTextField.placeholderText", "Escribe al equipo y presiona Enter");
        escribir.addActionListener(e -> {
            servicio.enviar(escribir.getText());
            escribir.setText("");
        });
        JPanel mensajesPanel = new JPanel(new BorderLayout(0, 8));
        mensajesPanel.setOpaque(false);
        mensajesPanel.setBorder(BorderFactory.createEmptyBorder(4, 10, 10, 10));
        mensajesPanel.add(desplazable(listaMensajes), BorderLayout.CENTER);
        mensajesPanel.add(escribir, BorderLayout.SOUTH);

        // Avisos: clic en uno lleva a lo que avisa.
        listaAvisos.setCellRenderer((l, n, i, sel, foco) -> aviso(n, sel));
        listaAvisos.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = listaAvisos.locationToIndex(e.getPoint());
                if (i >= 0 && avisos.get(i).accion() != null) {
                    avisos.get(i).accion().run();
                }
            }
        });
        JButton borrar = new JButton("Borrar avisos");
        borrar.putClientProperty("JButton.buttonType", "borderless");
        borrar.setContentAreaFilled(false);
        borrar.addActionListener(e -> notificaciones.limpiar());
        JPanel avisosPanel = new JPanel(new BorderLayout(0, 6));
        avisosPanel.setOpaque(false);
        avisosPanel.setBorder(BorderFactory.createEmptyBorder(4, 10, 10, 10));
        avisosPanel.add(desplazable(listaAvisos), BorderLayout.CENTER);
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pie.setOpaque(false);
        pie.add(borrar);
        avisosPanel.add(pie, BorderLayout.SOUTH);

        cuerpo.setOpaque(false);
        cuerpo.add(mensajesPanel, "mensajes");
        cuerpo.add(avisosPanel, "avisos");
        add(arriba, BorderLayout.NORTH);
        add(cuerpo, BorderLayout.CENTER);
        pintar();
    }

    private static JScrollPane desplazable(JComponent c) {
        JScrollPane s = new JScrollPane(c);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setOpaque(false);
        s.setOpaque(false);
        return s;
    }

    private JComponent burbuja(Pizarra.Mensaje m) {
        boolean mio = m.autor().equalsIgnoreCase(servicio.yo());
        JPanel fila = new JPanel(new BorderLayout(0, 2));
        fila.setOpaque(false);
        fila.setBorder(BorderFactory.createEmptyBorder(5, 0, 5, 0));
        JLabel quien = new JLabel((mio ? "Tú" : m.autor()) + "  ·  "
                + m.cuando().atZone(ZoneId.systemDefault()).format(HORA));
        quien.setFont(quien.getFont().deriveFont(Font.BOLD, 11f));
        quien.setForeground(mio ? TemaInterfaz.TENUE : colorDe(m.autor()));
        JLabel texto = new JLabel("<html><body style='width:220px'>" + Html.conSaltos(m.texto()) + "</body></html>");
        texto.setForeground(TemaInterfaz.TEXTO);
        texto.setOpaque(true);
        texto.setBackground(mio ? TemaInterfaz.SELECCION : TemaInterfaz.ELEVADO);
        texto.setBorder(BorderFactory.createEmptyBorder(6, 9, 6, 9));
        fila.add(quien, BorderLayout.NORTH);
        fila.add(texto, BorderLayout.CENTER);
        return fila;
    }

    private JComponent aviso(Notificaciones.Nota n, boolean sel) {
        JLabel l = new JLabel("<html><body style='width:230px'><font color='#" + Html.hex(TemaInterfaz.TENUE) + "'>"
                + n.cuando().format(HORA) + "</font>&nbsp;&nbsp;" + Html.conSaltos(n.texto()) + "</body></html>");
        l.setForeground(TemaInterfaz.TEXTO);
        l.setOpaque(true);
        l.setBackground(sel ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(8, 4, 8, 4)));
        return l;
    }

    /** Cada persona con su color, siempre el mismo. */
    private static Color colorDe(String autor) {
        Paleta p = Paleta.actual();
        Color[] colores = {p.clave(), p.funcion(), p.cadena(), p.numero(), p.clave2(), p.tipo()};
        return colores[Math.floorMod(autor.toLowerCase(java.util.Locale.ROOT).hashCode(), colores.length)];
    }

    private void recargar() {
        boolean hay = servicio.hayProyecto();
        boolean lista = servicio.lista();
        activar.setVisible(hay && !lista);
        abrir.setVisible(lista);
        sincronizar.setVisible(lista);
        escribir.setEnabled(lista);
        String texto;
        if (!hay) {
            texto = "Abre una carpeta para trabajar en equipo.";
        } else if (!lista) {
            texto = "La pizarra y los mensajes se comparten con tu equipo por GitHub, sin tocar tu código.";
        } else {
            texto = (servicio.compartida() ? "● Compartida con GitHub" : "○ Solo en este equipo")
                    + "<br><font color='#" + Html.hex(TemaInterfaz.TENUE) + "'>" + Html.conSaltos(servicio.estado()) + "</font>";
        }
        estadoPizarra.setText("<html><body style='width:240px'>" + texto + "</body></html>");
        estadoPizarra.setForeground(TemaInterfaz.TEXTO);

        List<Pizarra.Mensaje> todos = servicio.mensajes();
        if (todos.size() != mensajes.size() || (!todos.isEmpty()
                && !todos.get(todos.size() - 1).id().equals(mensajes.get(mensajes.size() - 1).id()))) {
            mensajes.clear();
            todos.forEach(mensajes::addElement);
            if (!mensajes.isEmpty()) {
                listaMensajes.ensureIndexIsVisible(mensajes.size() - 1);
            }
        }
        escribir.putClientProperty("JTextField.placeholderText",
                lista ? "Escribe al equipo y presiona Enter" : "Activa la pizarra para escribir");
    }

    private void recargarAvisos() {
        avisos.clear();
        notificaciones.notas().forEach(avisos::addElement);
        int n = notificaciones.sinLeer();
        pestanaAvisos.setText(n > 0 ? "Avisos (" + n + ")" : "Avisos");
        if (isShowing() && pestanaAvisos.isSelected()) {
            notificaciones.leidas();
        }
    }

    void pintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, TemaInterfaz.LINEA));
        listaMensajes.setBackground(TemaInterfaz.FONDO);
        listaAvisos.setBackground(TemaInterfaz.FONDO);
        recargar();
        repaint();
    }


}
