package codice.ui;

import codice.comun.Html;
import codice.TemaInterfaz;
import codice.tiempo.Almacen;
import codice.tiempo.Entregas;
import codice.tiempo.Finanzas;
import codice.tiempo.Moneda;
import codice.tiempo.Nota;
import codice.tiempo.Pomodoro;
import codice.tiempo.Reportes;
import codice.tiempo.Sesion;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** Tiempo en pantalla: el pomodoro de hoy, las notas con entrega, las horas de la semana y el dinero. */
final class VentanaTiempo {
    private static final Locale ES = new Locale("es");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CORTA = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", ES);
    private static VentanaTiempo abierta;

    private final ServicioTiempo servicio;
    private final Almacen almacen;
    private final JFrame frame = new JFrame("Tiempo");
    private final JTabbedPane pestanas = new JTabbedPane();
    private final Timer refresco;
    private int vueltas;

    // Hoy
    private final JLabel reloj = new JLabel("25:00", SwingConstants.CENTER);
    private final JLabel fase = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel resumen = new JLabel(" ");
    private final JLabel proximas = new JLabel(" ");
    private final JComboBox<ItemNota> tarea = new JComboBox<>();
    private final JButton principal = new JButton("Iniciar");
    private final JButton saltar = new JButton("Saltar");
    private final JButton detener = new JButton("Detener");
    private boolean actualizandoTarea;

    // Notas
    private final ModeloNotas modeloNotas = new ModeloNotas();
    private final JTable tablaNotas = new JTable(modeloNotas);
    private final JCheckBox verHechas = new JCheckBox("Mostrar hechas");

    // Semana
    private LocalDate lunes = Reportes.lunes(LocalDate.now());
    private final JLabel tituloSemana = new JLabel(" ");
    private final TablaSimple tablaDias = new TablaSimple("Día", "Tiempo", "Valor");
    private final TablaSimple tablaProyectos = new TablaSimple("Proyecto", "Tiempo", "Valor");

    // Dinero
    private final JSpinner tarifa = new JSpinner(new SpinnerNumberModel(0, 0, 100_000_000, 500));
    private final JSpinner precio = new JSpinner(new SpinnerNumberModel(0, 0, 2_000_000_000, 10_000));
    private final JSpinner tarifaPropia = new JSpinner(new SpinnerNumberModel(0, 0, 100_000_000, 500));
    private final JSpinner horasEstimadas = new JSpinner(new SpinnerNumberModel(0, 0, 100_000, 1));
    private final JLabel resultadoProyecto = new JLabel(" ");
    private final JSpinner monto = new JSpinner(new SpinnerNumberModel(1_000_000, 0, 2_000_000_000, 10_000));
    private final JComboBox<String> tipoMonto = new JComboBox<>(new String[] {"Bruto (lo que emites)", "Líquido (lo que quieres recibir)"});
    private final JSpinner tasa = new JSpinner(new SpinnerNumberModel(Almacen.Config.RETENCION_REFERENCIA, 0.0, 50.0, 0.25));
    private final JLabel resultadoBoleta = new JLabel(" ");
    private final javax.swing.JComboBox<Moneda> moneda = new javax.swing.JComboBox<>(Moneda.values());
    private final JLabel tituloRetencion = new JLabel(" ");
    private final JLabel avisoRetencion = new JLabel(" ");
    private String proyectoMostrado = "";

    private record ItemNota(String id, String texto) {
        @Override
        public String toString() {
            return texto;
        }
    }

    private VentanaTiempo(Frame padre, ServicioTiempo servicio) {
        this.servicio = servicio;
        this.almacen = servicio.almacen();
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(860, 620);
        frame.setMinimumSize(new Dimension(700, 500));
        frame.setLocationRelativeTo(padre);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                refresco.stop();
                abierta = null;
            }
        });
        refresco = new Timer(1000, e -> {
            vivo();
            if (++vueltas % 5 == 0) {
                datos();
            }
        });
        cargarEntradas();
        datos();
        vivo();
        refresco.start();
    }

    static void mostrar(Frame padre, ServicioTiempo servicio, int pestana) {
        if (abierta == null) {
            abierta = new VentanaTiempo(padre, servicio);
        }
        abierta.pestanas.setSelectedIndex(Math.max(0, Math.min(3, pestana)));
        abierta.frame.setVisible(true);
        abierta.frame.toFront();
    }

    // ---------------------------------------------------------------- construcción

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        pestanas.addTab("Hoy", panelHoy());
        pestanas.addTab("Notas", panelNotas());
        pestanas.addTab("Semana", panelSemana());
        pestanas.addTab("Dinero", panelDinero());
        raiz.add(pestanas, BorderLayout.CENTER);
        return raiz;
    }

    private static JLabel texto(String t, Color color) {
        JLabel l = new JLabel(t);
        l.setForeground(color);
        return l;
    }

    private static JButton boton(String t, Runnable accion) {
        JButton b = new JButton(t);
        b.addActionListener(e -> accion.run());
        return b;
    }

    private JPanel panelHoy() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(16, 8, 8, 8));

        JPanel arriba = new JPanel(new BorderLayout(10, 0));
        arriba.setOpaque(false);
        arriba.add(texto("Tarea:", TemaInterfaz.TENUE), BorderLayout.WEST);
        arriba.add(tarea, BorderLayout.CENTER);
        tarea.addActionListener(e -> {
            if (!actualizandoTarea && tarea.getSelectedItem() instanceof ItemNota item) {
                servicio.notaActiva(item.id());
            }
        });
        p.add(arriba, BorderLayout.NORTH);

        reloj.setFont(TemaInterfaz.fuenteMarca(84));
        reloj.setForeground(TemaInterfaz.TEXTO);
        fase.setFont(fase.getFont().deriveFont(15f));
        fase.setForeground(TemaInterfaz.ACENTO);
        JPanel centro = new JPanel(new BorderLayout(0, 4));
        centro.setOpaque(false);
        centro.add(reloj, BorderLayout.CENTER);
        centro.add(fase, BorderLayout.SOUTH);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        botones.setOpaque(false);
        principal.addActionListener(e -> servicio.alternarPomodoro());
        saltar.addActionListener(e -> servicio.saltar());
        detener.addActionListener(e -> servicio.detener());
        botones.add(principal);
        botones.add(saltar);
        botones.add(detener);
        botones.add(boton("Ajustes…", this::ajustesPomodoro));
        JPanel medio = new JPanel(new BorderLayout());
        medio.setOpaque(false);
        medio.add(centro, BorderLayout.CENTER);
        medio.add(botones, BorderLayout.SOUTH);
        p.add(medio, BorderLayout.CENTER);

        JPanel pie = new JPanel(new BorderLayout(0, 8));
        pie.setOpaque(false);
        resumen.setForeground(TemaInterfaz.TEXTO);
        proximas.setForeground(TemaInterfaz.TENUE);
        pie.add(resumen, BorderLayout.NORTH);
        pie.add(proximas, BorderLayout.CENTER);
        p.add(pie, BorderLayout.SOUTH);
        return p;
    }

    private JPanel panelNotas() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        tablaNotas.setBackground(TemaInterfaz.FONDO);
        tablaNotas.setForeground(TemaInterfaz.TEXTO);
        tablaNotas.setSelectionBackground(TemaInterfaz.MARCA);
        tablaNotas.setSelectionForeground(TemaInterfaz.TEXTO);
        tablaNotas.setRowHeight(26);
        tablaNotas.setShowGrid(false);
        tablaNotas.setFillsViewportHeight(true);
        tablaNotas.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaNotas.setAutoCreateRowSorter(false);
        tablaNotas.getColumnModel().getColumn(0).setMaxWidth(36);
        tablaNotas.getColumnModel().getColumn(1).setPreferredWidth(280);
        tablaNotas.getColumnModel().getColumn(2).setPreferredWidth(140);
        tablaNotas.getColumnModel().getColumn(3).setPreferredWidth(170);
        tablaNotas.getColumnModel().getColumn(3).setCellRenderer(new RenderEstado());
        tablaNotas.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editarSeleccionada();
                }
            }
        });
        JScrollPane desplazamiento = new JScrollPane(tablaNotas);
        desplazamiento.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        desplazamiento.getViewport().setBackground(TemaInterfaz.FONDO);
        p.add(desplazamiento, BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        botones.setOpaque(false);
        botones.add(boton("Nueva nota…", this::nuevaNota));
        botones.add(boton("Editar…", this::editarSeleccionada));
        botones.add(boton("Pomodoro con esta nota", this::pomodoroConSeleccionada));
        botones.add(boton("Borrar", this::borrarSeleccionada));
        verHechas.setOpaque(false);
        verHechas.setForeground(TemaInterfaz.TENUE);
        verHechas.addActionListener(e -> datos());
        botones.add(verHechas);
        p.add(botones, BorderLayout.SOUTH);
        return p;
    }

    private JPanel panelSemana() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        nav.setOpaque(false);
        nav.add(boton("◀", () -> {
            lunes = lunes.minusWeeks(1);
            datos();
        }));
        nav.add(boton("Esta semana", () -> {
            lunes = Reportes.lunes(LocalDate.now());
            datos();
        }));
        nav.add(boton("▶", () -> {
            lunes = lunes.plusWeeks(1);
            datos();
        }));
        tituloSemana.setForeground(TemaInterfaz.TEXTO);
        nav.add(tituloSemana);
        p.add(nav, BorderLayout.NORTH);
        JPanel tablas = new JPanel(new java.awt.GridLayout(2, 1, 0, 10));
        tablas.setOpaque(false);
        tablas.add(tablaDias.envuelta("Por día (proyecto actual)"));
        tablas.add(tablaProyectos.envuelta("Por proyecto"));
        p.add(tablas, BorderLayout.CENTER);
        return p;
    }

    private JPanel panelDinero() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 8, 8, 8));
        int y = 0;
        y = titulo(p, y, "Tu tarifa");
        moneda.setSelectedItem(almacen.config().moneda());
        moneda.addActionListener(e -> cambiarMoneda());
        y = fila(p, y, "Moneda", moneda);
        y = fila(p, y, "Tarifa por hora", tarifa);
        y = fila(p, y, "", boton("Guardar tarifa", this::guardarTarifa));
        y = titulo(p, y, "Este proyecto");
        y = fila(p, y, "Precio cerrado", precio);
        y = fila(p, y, "Tarifa propia (0 = la general)", tarifaPropia);
        y = fila(p, y, "Horas que calculaste", horasEstimadas);
        y = fila(p, y, "", boton("Guardar proyecto", this::guardarProyecto));
        resultadoProyecto.setForeground(TemaInterfaz.TEXTO);
        y = fila(p, y, "Resultado", resultadoProyecto);
        tituloRetencion.setText(almacen.config().moneda().tituloRetencion);
        y = titulo(p, y, tituloRetencion);
        y = fila(p, y, "Monto", monto);
        y = fila(p, y, "Es el monto…", tipoMonto);
        y = fila(p, y, "Retención (%)", tasa);
        y = fila(p, y, "", boton("Calcular", this::calcularBoleta));
        y = fila(p, y, "Resultado", resultadoBoleta);
        JLabel aviso = avisoRetencion;
        avisoRetencion.setForeground(TemaInterfaz.TENUE);
        avisoRetencion.setText("<html><body style='width:430px'>" + almacen.config().moneda().avisoRetencion + "</body></html>");
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = y;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(6, 0, 0, 0);
        p.add(aviso, c);
        // Arriba y con desplazamiento: si la ventana es baja, nada se recorta.
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(p, BorderLayout.NORTH);
        JScrollPane desplazamiento = new JScrollPane(arriba);
        desplazamiento.setBorder(null);
        desplazamiento.setOpaque(false);
        desplazamiento.getViewport().setOpaque(false);
        desplazamiento.getVerticalScrollBar().setUnitIncrement(16);
        JPanel salida = new JPanel(new BorderLayout());
        salida.setOpaque(false);
        salida.add(desplazamiento, BorderLayout.CENTER);
        return salida;
    }

    private static int titulo(JPanel p, int y, String texto) {
        JLabel l = texto(texto, TemaInterfaz.ACENTO);
        l.setFont(l.getFont().deriveFont(java.awt.Font.BOLD, 14f));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = y;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(y == 0 ? 0 : 14, 0, 4, 0);
        p.add(l, c);
        return y + 1;
    }

    /** Un título que puede cambiar después (el de la retención cambia con la moneda). */
    private static int titulo(JPanel p, int y, JLabel l) {
        l.setForeground(TemaInterfaz.ACENTO);
        l.setFont(l.getFont().deriveFont(java.awt.Font.BOLD, 14f));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = y;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(14, 0, 4, 0);
        p.add(l, c);
        return y + 1;
    }

    private static int fila(JPanel p, int y, String etiqueta, Component campo) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(2, 0, 2, 14);
        p.add(texto(etiqueta, TemaInterfaz.TENUE), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(2, 0, 2, 0);
        if (campo instanceof JSpinner s) {
            s.setPreferredSize(new Dimension(160, s.getPreferredSize().height));
        }
        p.add(campo, c);
        return y + 1;
    }

    // ---------------------------------------------------------------- refresco

    /** Lo que cambia cada segundo: el reloj, la fase y los botones. */
    private void vivo() {
        Pomodoro p = servicio.pomodoro();
        Instant ahora = Instant.now();
        Duration mostrar = p.fase() == Pomodoro.Fase.INACTIVO ? p.duracionDeFase(Pomodoro.Fase.FOCO) : p.restante(ahora);
        reloj.setText(Finanzas.reloj(mostrar));
        reloj.setForeground(p.fase() == Pomodoro.Fase.FOCO && p.corriendo() ? TemaInterfaz.ACENTO : TemaInterfaz.TEXTO);
        fase.setText(switch (p.fase()) {
            case INACTIVO -> "Listo para enfocarte";
            case FOCO -> "FOCO " + p.focoActual() + " de " + p.ajustes().cadaCiclos() + (p.corriendo() ? "" : " · en pausa");
            case PAUSA_CORTA -> "Descanso corto" + (p.corriendo() ? "" : " · en pausa");
            case PAUSA_LARGA -> "Descanso largo" + (p.corriendo() ? "" : " · en pausa");
        });
        principal.setText(p.fase() == Pomodoro.Fase.INACTIVO ? "Iniciar foco" : p.corriendo() ? "Pausar" : "Continuar");
        saltar.setEnabled(p.fase() != Pomodoro.Fase.INACTIVO);
        detener.setEnabled(p.fase() != Pomodoro.Fase.INACTIVO);
        long tarifaHora = almacen.tarifaDe(servicio.proyecto());
        resumen.setText("<html>Hoy en <b>" + servicio.nombreProyecto() + "</b>: " + Finanzas.horas(servicio.hoy())
                + (tarifaHora > 0 ? " · " + plata(servicio.valorHoy()) + " (a " + plata(tarifaHora) + "/h)"
                : " · define tu tarifa en Dinero para ver cuánto vale") + "</html>");
    }

    /** Lo que cambia cuando hay datos nuevos: tablas, entregas y cuentas. */
    private void datos() {
        if (!servicio.proyecto().equals(proyectoMostrado)) {
            cargarEntradas();
        }
        refrescarTarea();
        modeloNotas.poner(almacen.notas(), verHechas.isSelected());
        proximas.setText(textoProximas());
        refrescarSemana();
        refrescarProyecto();
    }

    private void refrescarTarea() {
        actualizandoTarea = true;
        try {
            tarea.removeAllItems();
            tarea.addItem(new ItemNota("", "(sin tarea)"));
            ItemNota elegido = null;
            for (Nota n : almacen.notas()) {
                if (!n.hecha() && (n.proyecto().isBlank() || n.proyecto().equals(servicio.proyecto()))) {
                    ItemNota item = new ItemNota(n.id(), n.titulo());
                    tarea.addItem(item);
                    if (n.id().equals(servicio.notaActiva())) {
                        elegido = item;
                    }
                }
            }
            if (elegido != null) {
                tarea.setSelectedItem(elegido);
            }
        } finally {
            actualizandoTarea = false;
        }
    }

    private String textoProximas() {
        List<Nota> pendientes = new ArrayList<>();
        for (Nota n : almacen.notas()) {
            if (!n.hecha() && n.entrega() != null) {
                pendientes.add(n);
            }
        }
        pendientes.sort((a, b) -> a.entrega().compareTo(b.entrega()));
        if (pendientes.isEmpty()) {
            return "<html>Sin entregas pendientes. Crea una nota con fecha en la pestaña Notas.</html>";
        }
        StringBuilder sb = new StringBuilder("<html><b>Próximas entregas</b><br>");
        LocalDateTime ahora = LocalDateTime.now();
        for (Nota n : pendientes.subList(0, Math.min(4, pendientes.size()))) {
            sb.append("• ").append(Html.escapar(n.titulo())).append(" — ").append(Entregas.restante(n, ahora)).append("<br>");
        }
        return sb.append("</html>").toString();
    }

    private void refrescarSemana() {
        tituloSemana.setText("   Semana del " + lunes.format(DateTimeFormatter.ofPattern("d MMM", ES)).replace(".", "")
                + " al " + lunes.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM yyyy", ES)).replace(".", ""));
        List<Sesion> sesiones = servicio.conAbiertas();
        long tarifaHora = almacen.tarifaDe(servicio.proyecto());
        List<String[]> filas = new ArrayList<>();
        Duration total = Duration.ZERO;
        Map<LocalDate, Duration> dias = Reportes.porDia(sesiones, servicio.proyecto(), lunes, lunes.plusDays(6));
        for (Map.Entry<LocalDate, Duration> e : dias.entrySet()) {
            String nombre = e.getKey().getDayOfWeek().getDisplayName(TextStyle.FULL, ES) + " " + e.getKey().getDayOfMonth();
            filas.add(new String[] {nombre, Finanzas.horas(e.getValue()), dinero(e.getValue(), tarifaHora)});
            total = total.plus(e.getValue());
        }
        filas.add(new String[] {"Total", Finanzas.horas(total), dinero(total, tarifaHora)});
        tablaDias.poner(filas);
        List<String[]> proyectos = new ArrayList<>();
        for (Map.Entry<String, Duration> e : Reportes.porProyecto(sesiones, lunes, lunes.plusDays(6)).entrySet()) {
            proyectos.add(new String[] {almacen.proyecto(e.getKey()).nombre(), Finanzas.horas(e.getValue()),
                    dinero(e.getValue(), almacen.tarifaDe(e.getKey()))});
        }
        tablaProyectos.poner(proyectos);
    }

    private String dinero(Duration d, long tarifaHora) {
        return tarifaHora > 0 ? plata(Finanzas.valor(d, tarifaHora)) : "—";
    }

    private void refrescarProyecto() {
        Almacen.Proyecto proy = almacen.proyecto(servicio.proyecto());
        Duration trabajado = servicio.totalDelProyecto();
        long tarifaHora = almacen.tarifaDe(servicio.proyecto());
        StringBuilder sb = new StringBuilder("<html><body style='width:430px'>Trabajado en total: <b>" + Finanzas.horas(trabajado) + "</b>");
        if (tarifaHora > 0) {
            sb.append("<br>A tu tarifa valen: <b>").append(plata(Finanzas.valor(trabajado, tarifaHora))).append("</b>");
        }
        if (proy.precio() > 0) {
            long real = Finanzas.gananciaPorHora(proy.precio(), trabajado);
            sb.append("<br>Ganas realmente por hora: <b>").append(real > 0 ? plata(real) : "(aún sin horas)").append("</b>");
            if (tarifaHora > 0 && real > 0) {
                sb.append(real >= tarifaHora ? " · por encima de tu tarifa" : " · <span style='color:#E3896C'>por debajo de tu tarifa</span>");
            }
        }
        if (proy.horasEstimadas() > 0) {
            Duration estimado = Duration.ofHours(proy.horasEstimadas());
            Duration diferencia = trabajado.minus(estimado);
            sb.append("<br>Calculaste ").append(proy.horasEstimadas()).append(" h · ")
                    .append(diferencia.isNegative() ? "te sobran " + Finanzas.horas(diferencia.negated())
                    : "te pasaste por " + Finanzas.horas(diferencia));
        }
        resultadoProyecto.setText(sb.append("</body></html>").toString());
    }

    /** Pone en los campos lo guardado; solo al abrir o al cambiar de proyecto, para no pisar lo que se escribe. */
    private void cargarEntradas() {
        proyectoMostrado = servicio.proyecto();
        tarifa.setValue((int) Math.min(100_000_000, almacen.config().tarifaHora()));
        tasa.setValue(almacen.config().retencion());
        moneda.setSelectedItem(almacen.config().moneda());
        Almacen.Proyecto p = almacen.proyecto(proyectoMostrado);
        precio.setValue((int) Math.min(2_000_000_000L, p.precio()));
        tarifaPropia.setValue((int) Math.min(100_000_000, p.tarifa()));
        horasEstimadas.setValue(p.horasEstimadas());
    }

    // ---------------------------------------------------------------- acciones

    private void guardarTarifa() {
        Almacen.Config c = almacen.config();
        almacen.config(new Almacen.Config(c.pomodoro(), ((Number) tarifa.getValue()).longValue(),
                ((Number) tasa.getValue()).doubleValue(), c.sonido(), c.moneda()));
        servicio.guardar();
        datos();
        vivo();
    }

    private void guardarProyecto() {
        almacen.proyecto(new Almacen.Proyecto(servicio.proyecto(), ((Number) precio.getValue()).longValue(),
                ((Number) tarifaPropia.getValue()).longValue(), ((Number) horasEstimadas.getValue()).intValue()));
        servicio.guardar();
        datos();
        vivo();
    }

    /** Un monto en la moneda elegida. */
    private String plata(long monto) {
        return Finanzas.dinero(monto, almacen.config().moneda());
    }

    /** Cambiar de moneda: se guarda, se ajustan los títulos y se sugiere la retención típica. */
    private void cambiarMoneda() {
        Moneda nueva = (Moneda) moneda.getSelectedItem();
        Almacen.Config c = almacen.config();
        if (nueva == null || nueva == c.moneda()) {
            return;
        }
        almacen.config(new Almacen.Config(c.pomodoro(), c.tarifaHora(), nueva.retencionSugerida, c.sonido(), nueva));
        tasa.setValue(nueva.retencionSugerida);
        tituloRetencion.setText(nueva.tituloRetencion);
        avisoRetencion.setText("<html><body style='width:430px'>" + nueva.avisoRetencion + "</body></html>");
        resultadoBoleta.setText(" ");
        servicio.guardar();
        datos();
        vivo();
    }

    private void calcularBoleta() {
        long cantidad = ((Number) monto.getValue()).longValue();
        double t = ((Number) tasa.getValue()).doubleValue();
        Finanzas.Boleta b = tipoMonto.getSelectedIndex() == 0 ? Finanzas.deBruto(cantidad, t) : Finanzas.deLiquido(cantidad, t);
        resultadoBoleta.setText("<html><body style='width:430px'>" + (almacen.config().moneda() == Moneda.CLP ? "Emites" : "Facturas")
                + ": <b>" + plata(b.bruto()) + "</b> · Retención (" + t + " %): "
                + plata(b.retencion()) + " · Recibes: <b>" + plata(b.liquido()) + "</b></body></html>");
        resultadoBoleta.setForeground(TemaInterfaz.TEXTO);
    }

    private void ajustesPomodoro() {
        Pomodoro.Ajustes a = servicio.pomodoro().ajustes();
        JSpinner foco = new JSpinner(new SpinnerNumberModel(a.focoMin(), 1, 180, 5));
        JSpinner corta = new JSpinner(new SpinnerNumberModel(a.cortaMin(), 1, 60, 1));
        JSpinner larga = new JSpinner(new SpinnerNumberModel(a.largaMin(), 1, 120, 5));
        JSpinner cada = new JSpinner(new SpinnerNumberModel(a.cadaCiclos(), 2, 12, 1));
        JCheckBox auto = new JCheckBox("Empezar solo la fase siguiente", a.autoSiguiente());
        JCheckBox sonido = new JCheckBox("Sonar una campanita al terminar", almacen.config().sonido());
        JPanel panel = new JPanel(new GridBagLayout());
        int y = 0;
        y = fila(panel, y, "Foco (min)", foco);
        y = fila(panel, y, "Descanso corto (min)", corta);
        y = fila(panel, y, "Descanso largo (min)", larga);
        y = fila(panel, y, "Descanso largo cada (focos)", cada);
        y = fila(panel, y, "", auto);
        fila(panel, y, "", sonido);
        if (JOptionPane.showConfirmDialog(frame, panel, "Pomodoro", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        Pomodoro.Ajustes nuevos = new Pomodoro.Ajustes(((Number) foco.getValue()).intValue(),
                ((Number) corta.getValue()).intValue(), ((Number) larga.getValue()).intValue(),
                ((Number) cada.getValue()).intValue(), auto.isSelected());
        Almacen.Config c = almacen.config();
        almacen.config(new Almacen.Config(nuevos, c.tarifaHora(), c.retencion(), sonido.isSelected(), c.moneda()));
        servicio.ajustarPomodoro(nuevos);
        servicio.guardar();
        vivo();
    }

    private Nota seleccionada() {
        int fila = tablaNotas.getSelectedRow();
        return fila < 0 ? null : modeloNotas.en(fila);
    }

    private void nuevaNota() {
        Nota n = dialogoNota(null);
        if (n != null) {
            almacen.guardarNota(n);
            servicio.guardar();
            datos();
        }
    }

    private void editarSeleccionada() {
        Nota actual = seleccionada();
        if (actual == null) {
            return;
        }
        Nota n = dialogoNota(actual);
        if (n != null) {
            almacen.guardarNota(n);
            servicio.guardar();
            datos();
        }
    }

    private void borrarSeleccionada() {
        Nota n = seleccionada();
        if (n != null && JOptionPane.showConfirmDialog(frame, "¿Borrar «" + n.titulo() + "»?", "Tiempo",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            almacen.borrarNota(n.id());
            servicio.guardar();
            datos();
        }
    }

    private void pomodoroConSeleccionada() {
        Nota n = seleccionada();
        if (n != null) {
            servicio.notaActiva(n.id());
            pestanas.setSelectedIndex(0);
            datos();
            if (servicio.pomodoro().fase() == Pomodoro.Fase.INACTIVO) {
                servicio.iniciarPomodoro(n.id());
            }
        }
    }

    /** Pide los datos de una nota; null si se cancela o hay un dato mal escrito. */
    private Nota dialogoNota(Nota existente) {
        JTextField titulo = new JTextField(existente == null ? "" : existente.titulo(), 30);
        JTextArea detalle = new JTextArea(existente == null ? "" : existente.texto(), 4, 30);
        detalle.setLineWrap(true);
        detalle.setWrapStyleWord(true);
        boolean tieneEntrega = existente != null && existente.entrega() != null;
        JCheckBox conEntrega = new JCheckBox("Tiene entrega", existente == null || tieneEntrega);
        LocalDateTime base = tieneEntrega ? existente.entrega() : LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
        JTextField fecha = new JTextField(base.format(FECHA), 9);
        JTextField hora = new JTextField(base.format(HORA), 5);
        JSpinner estimado = new JSpinner(new SpinnerNumberModel(existente == null ? 0 : existente.estimadoMin(), 0, 2400, 15));
        JPanel rapidos = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        rapidos.add(boton("Hoy 18:00", () -> poner(fecha, hora, LocalDate.now(), LocalTime.of(18, 0))));
        rapidos.add(boton("Mañana 10:00", () -> poner(fecha, hora, LocalDate.now().plusDays(1), LocalTime.of(10, 0))));
        rapidos.add(boton("Viernes 17:00", () -> poner(fecha, hora,
                LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY)), LocalTime.of(17, 0))));
        rapidos.add(boton("En 1 semana", () -> poner(fecha, hora, LocalDate.now().plusWeeks(1), LocalTime.of(10, 0))));
        JPanel fechas = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        fechas.add(conEntrega);
        fechas.add(fecha);
        fechas.add(hora);
        JPanel panel = new JPanel(new GridBagLayout());
        int y = 0;
        y = fila(panel, y, "Título", titulo);
        y = fila(panel, y, "Detalle", new JScrollPane(detalle));
        y = fila(panel, y, "Entrega", fechas);
        y = fila(panel, y, "", rapidos);
        fila(panel, y, "Estimado (min)", estimado);
        while (true) {
            if (JOptionPane.showConfirmDialog(frame, panel, existente == null ? "Nueva nota" : "Editar nota",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
                return null;
            }
            if (titulo.getText().isBlank()) {
                JOptionPane.showMessageDialog(frame, "Ponle un título a la nota.");
                continue;
            }
            LocalDateTime entrega = null;
            if (conEntrega.isSelected()) {
                try {
                    entrega = LocalDateTime.of(LocalDate.parse(fecha.getText().strip(), FECHA),
                            LocalTime.parse(hora.getText().strip(), HORA));
                } catch (DateTimeParseException e) {
                    JOptionPane.showMessageDialog(frame, "La fecha va como 2026-10-24 y la hora como 17:30.");
                    continue;
                }
            }
            int min = ((Number) estimado.getValue()).intValue();
            return existente == null
                    ? Nota.nueva(titulo.getText(), detalle.getText(), entrega, servicio.proyecto(), min, LocalDateTime.now())
                    : existente.editada(titulo.getText(), detalle.getText(), entrega, min);
        }
    }

    private static void poner(JTextField fecha, JTextField hora, LocalDate d, LocalTime h) {
        fecha.setText(d.format(FECHA));
        hora.setText(h.format(HORA));
    }


    // ---------------------------------------------------------------- modelos

    private final class ModeloNotas extends AbstractTableModel {
        private final String[] columnas = {"", "Nota", "Entrega", "Estado", "Estimado", "Hecho"};
        private List<Nota> filas = List.of();

        void poner(List<Nota> todas, boolean conHechas) {
            List<Nota> visibles = new ArrayList<>();
            for (Nota n : todas) {
                if (conHechas || !n.hecha()) {
                    visibles.add(n);
                }
            }
            visibles.sort((a, b) -> {
                if (a.hecha() != b.hecha()) {
                    return a.hecha() ? 1 : -1;
                }
                if (a.entrega() == null || b.entrega() == null) {
                    return a.entrega() == null ? (b.entrega() == null ? 0 : 1) : -1;
                }
                return a.entrega().compareTo(b.entrega());
            });
            String elegida = seleccionada() == null ? null : seleccionada().id();
            filas = visibles;
            fireTableDataChanged();
            for (int i = 0; i < filas.size() && elegida != null; i++) {
                if (filas.get(i).id().equals(elegida)) {
                    tablaNotas.setRowSelectionInterval(i, i);
                }
            }
        }

        Nota en(int fila) {
            return filas.get(fila);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return columnas.length;
        }

        @Override
        public String getColumnName(int c) {
            return columnas[c];
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == 0 ? Boolean.class : c == 3 ? Nota.class : String.class;
        }

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return columna == 0;
        }

        @Override
        public void setValueAt(Object valor, int fila, int columna) {
            if (columna == 0) {
                Nota n = filas.get(fila);
                almacen.guardarNota(n.conHecha(Boolean.TRUE.equals(valor)));
                servicio.guardar();
                datos();
            }
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            Nota n = filas.get(fila);
            return switch (columna) {
                case 0 -> n.hecha();
                case 1 -> n.titulo();
                case 2 -> n.entrega() == null ? "—" : n.entrega().format(CORTA).replace(".", "");
                case 3 -> n;
                case 4 -> n.estimadoMin() == 0 ? "—" : Finanzas.horas(Duration.ofMinutes(n.estimadoMin()));
                default -> {
                    Duration real = Reportes.enNota(almacen.sesiones(), n.id());
                    yield real.isZero() ? "—" : Finanzas.horas(real);
                }
            };
        }
    }

    /** El estado con color y la cuenta atrás en palabras. */
    private static final class RenderEstado extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tabla, Object valor, boolean sel, boolean foco, int fila,
                                                      int columna) {
            super.getTableCellRendererComponent(tabla, "", sel, foco, fila, columna);
            if (valor instanceof Nota n) {
                LocalDateTime ahora = LocalDateTime.now();
                Entregas.Estado e = Entregas.estado(n, ahora);
                setText(switch (e) {
                    case HECHA -> "Hecha";
                    case SIN_FECHA -> "Sin fecha";
                    default -> Entregas.restante(n, ahora);
                });
                setForeground(sel ? TemaInterfaz.TEXTO : e == Entregas.Estado.VENCIDA ? TemaInterfaz.PELIGRO
                        : e == Entregas.Estado.HOY ? TemaInterfaz.AVISO : e == Entregas.Estado.HECHA ? TemaInterfaz.TENUE : TemaInterfaz.TEXTO);
            }
            return this;
        }
    }

    /** Una tabla de texto sin edición, con título. */
    private static final class TablaSimple {
        private final String[] columnas;
        private final AbstractTableModel modelo;
        private final JTable tabla;
        private List<String[]> filas = List.of();

        TablaSimple(String... columnas) {
            this.columnas = columnas;
            this.modelo = new AbstractTableModel() {
                @Override
                public int getRowCount() {
                    return filas.size();
                }

                @Override
                public int getColumnCount() {
                    return columnas.length;
                }

                @Override
                public String getColumnName(int c) {
                    return columnas[c];
                }

                @Override
                public Object getValueAt(int f, int c) {
                    return filas.get(f)[c];
                }
            };
            tabla = new JTable(modelo);
            tabla.setBackground(TemaInterfaz.FONDO);
            tabla.setForeground(TemaInterfaz.TEXTO);
            tabla.setRowHeight(24);
            tabla.setShowGrid(false);
            tabla.setFillsViewportHeight(true);
        }

        void poner(List<String[]> nuevas) {
            filas = nuevas;
            modelo.fireTableDataChanged();
        }

        JPanel envuelta(String titulo) {
            JPanel p = new JPanel(new BorderLayout(0, 4));
            p.setOpaque(false);
            p.add(texto(titulo, TemaInterfaz.TENUE), BorderLayout.NORTH);
            JScrollPane s = new JScrollPane(tabla);
            s.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
            s.getViewport().setBackground(TemaInterfaz.FONDO);
            p.add(s, BorderLayout.CENTER);
            return p;
        }
    }
}
