package codice.ui;

import codice.comun.Html;
import codice.Atajos;
import codice.TemaInterfaz;
import codice.git.Git;
import codice.git.SugerenciaCommit;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * GitHub en la barra lateral: rama, cambios, commit, subir, traer y publicar.
 * Todo corre en segundo plano para que el editor no se trabe mientras git trabaja.
 */
final class PanelGit extends JPanel {
    interface Host {
        Path carpeta();

        void abrir(Path archivo);

        void mostrarTexto(String nombre, String texto);

        /** El título de la tarea activa en Tiempo, para la sugerencia del commit. */
        default String tareaActiva() {
            return "";
        }

        /** Abre el resumen semanal de cambios. */
        default void resumenSemanal() {
        }
    }

    private final Host host;
    private final CardLayout cartas = new CardLayout();
    private final JPanel cuerpo = new JPanel(cartas);
    private final JLabel rama = new JLabel(" ");
    private final JLabel cuenta = new JLabel(" ");
    private final JLabel nota = new JLabel(" ");
    private final JLabel sinRepoTexto = new JLabel();
    private final JTextArea mensaje = new JTextArea(3, 10);
    private final DefaultListModel<Git.Cambio> modelo = new DefaultListModel<>();
    private final JList<Git.Cambio> lista = new JList<>(modelo);
    private final Set<String> elegidos = new HashSet<>();
    private final JButton commit = new JButton("Commit");
    private final JButton sugerir = new JButton("✦ Sugerir");
    private final JLabel consejos = new JLabel();
    private final JButton subir = new JButton("Subir");
    private final JButton traer = new JButton("Traer");
    private final JButton publicar = new JButton("Publicar en GitHub…");
    private final JButton iniciarSesion = new JButton("Iniciar sesión en GitHub");
    private JPanel sincronia;
    private Git git;
    private Git.Estado estado = Git.Estado.sinRepo();
    private boolean trabajando;
    private boolean conOrigin;

    PanelGit(Host host) {
        super(new BorderLayout());
        this.host = host;
        setBackground(TemaInterfaz.FONDO);

        JButton refrescar = new JButton("Actualizar");
        refrescar.putClientProperty("JButton.buttonType", "borderless");
        refrescar.setContentAreaFilled(false);
        refrescar.setForeground(TemaInterfaz.TENUE);
        refrescar.getModel().addChangeListener(e -> refrescar.setForeground(
                refrescar.getModel().isRollover() ? TemaInterfaz.TEXTO : TemaInterfaz.TENUE));
        refrescar.setFocusable(false);
        refrescar.addActionListener(e -> refrescar());
        JPanel cabeza = new JPanel(new BorderLayout());
        cabeza.setOpaque(false);
        cabeza.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 6));
        JPanel textos = new JPanel(new GridLayout(2, 1));
        textos.setOpaque(false);
        textos.add(rama);
        textos.add(cuenta);
        cabeza.add(textos, BorderLayout.CENTER);
        cabeza.add(refrescar, BorderLayout.EAST);
        iniciarSesion.setVisible(false);
        JPanel sesion = new JPanel(new BorderLayout());
        sesion.setOpaque(false);
        sesion.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 6));
        sesion.add(iniciarSesion, BorderLayout.CENTER);
        cabeza.add(sesion, BorderLayout.SOUTH);
        add(cabeza, BorderLayout.NORTH);

        cuerpo.setOpaque(false);
        cuerpo.add(vacio("Abre una carpeta para ver sus cambios."), "sin-carpeta");
        cuerpo.add(vacio("No encuentro git. En Mac se instala con: xcode-select --install"), "sin-git");
        cuerpo.add(panelSinRepo(), "sin-repo");
        cuerpo.add(panelRepo(), "repo");
        add(cuerpo, BorderLayout.CENTER);

        nota.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));
        add(nota, BorderLayout.SOUTH);
        iniciarSesion.addActionListener(e -> iniciarSesion());
        pintar();
    }

    /** Commits sin subir según la última lectura, o -1 si no hay repositorio. */
    int porSubir() {
        return git != null && estado.repo() ? estado.adelante() : -1;
    }

    /** Archivos con cambios según la última lectura, o -1 si no hay repositorio. */
    int cambios() {
        return git != null && estado.repo() ? estado.cambios().size() : -1;
    }

    /** Vuelve a leer el repositorio de la carpeta abierta. */
    void refrescar() {
        Path carpeta = host.carpeta();
        if (carpeta == null) {
            git = null;
            cartas.show(cuerpo, "sin-carpeta");
            rama.setText("GitHub");
            cuenta.setText(" ");
            return;
        }
        if (git == null || !git.carpeta().equals(carpeta)) {
            git = new Git(carpeta);
            cuentaLeida = false;
        }
        Git actual = git;
        trabajar(null, () -> {
            Git.Estado e = actual.estado();
            boolean origin = e.repo() && actual.tieneOrigin();
            String quien = cuentaLeida ? null : actual.cuenta();
            return new Object[] {e, origin, quien};
        }, r -> {
            Object[] datos = (Object[]) r;
            if (actual != git) {
                return;
            }
            mostrar((Git.Estado) datos[0], (Boolean) datos[1]);
            if (datos[2] != null) {
                cuentaLeida = true;
                fijarCuenta((String) datos[2]);
            }
        });
    }

    private boolean cuentaLeida;

    private void fijarCuenta(String login) {
        if (!git.hayGh()) {
            cuenta.setText("Sin GitHub CLI · brew install gh");
            iniciarSesion.setVisible(false);
        } else if (login.isEmpty()) {
            cuenta.setText("Sin sesión de GitHub");
            iniciarSesion.setVisible(true);
        } else {
            cuenta.setText("@" + login);
            iniciarSesion.setVisible(false);
        }
    }

    private void mostrar(Git.Estado e, boolean origin) {
        estado = e;
        conOrigin = origin;
        if (!git.hayGit()) {
            cartas.show(cuerpo, "sin-git");
            return;
        }
        if (!e.repo()) {
            rama.setText("Sin repositorio");
            sinRepoTexto.setText("<html>Esta carpeta todavía no usa git. "
                    + "Crea el repositorio aquí y después publícalo en GitHub.</html>");
            cartas.show(cuerpo, "sin-repo");
            return;
        }
        StringBuilder r = new StringBuilder("Rama ").append(e.rama().isEmpty() ? "(sin rama)" : e.rama());
        if (e.adelante() > 0) {
            r.append("   ↑").append(e.adelante());
        }
        if (e.atras() > 0) {
            r.append("   ↓").append(e.atras());
        }
        rama.setText(r.toString());
        Set<String> rutas = new HashSet<>();
        for (Git.Cambio c : e.cambios()) {
            rutas.add(c.ruta());
        }
        // Lo nuevo entra marcado; lo que ya se desmarcó sigue desmarcado.
        Set<String> antes = new HashSet<>();
        for (int i = 0; i < modelo.size(); i++) {
            antes.add(modelo.get(i).ruta());
        }
        elegidos.retainAll(rutas);
        for (String ruta : rutas) {
            if (!antes.contains(ruta)) {
                elegidos.add(ruta);
            }
        }
        modelo.clear();
        for (Git.Cambio c : e.cambios()) {
            modelo.addElement(c);
        }
        commit.setText(elegidos.isEmpty() ? "Commit" : "Commit (" + elegidos.size() + ")");
        subir.setText(e.adelante() > 0 ? "Subir ↑" + e.adelante() : "Subir");
        traer.setText(e.atras() > 0 ? "Traer ↓" + e.atras() : "Traer");
        publicar.setVisible(!origin);
        sincronia.setVisible(origin);
        cartas.show(cuerpo, "repo");
        botones();
    }

    private JComponent panelSinRepo() {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        sinRepoTexto.setAlignmentX(LEFT_ALIGNMENT);
        p.add(sinRepoTexto);
        JButton crear = new JButton("Crear repositorio aquí");
        crear.setAlignmentX(LEFT_ALIGNMENT);
        crear.addActionListener(e -> trabajar("Creando el repositorio…", () -> git.iniciar(), r -> {
            avisar((Git.Salida) r, "Listo: la carpeta ya usa git.");
            refrescar();
        }));
        p.add(espacio());
        p.add(crear);
        p.add(espacio());
        JButton publicarAqui = new JButton("Crear y publicar en GitHub…");
        publicarAqui.setAlignmentX(LEFT_ALIGNMENT);
        publicarAqui.addActionListener(e -> publicar(true));
        p.add(publicarAqui);
        return p;
    }

    private JComponent panelRepo() {
        mensaje.setLineWrap(true);
        mensaje.setWrapStyleWord(true);
        mensaje.setFont(TemaInterfaz.fuenteMono(12));
        mensaje.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        mensaje.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, Atajos.MENU), "codice-commit");
        mensaje.getActionMap().put("codice-commit", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                hacerCommit();
            }
        });
        JScrollPane scrollMensaje = new JScrollPane(mensaje);
        scrollMensaje.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        JLabel ayuda = new JLabel("⌘Enter hace el commit");
        ayuda.setFont(ayuda.getFont().deriveFont(11f));
        ayuda.setForeground(TemaInterfaz.TENUE);

        commit.addActionListener(e -> hacerCommit());
        subir.addActionListener(e -> trabajar("Subiendo a GitHub…", () -> git.subir(), r -> {
            avisar((Git.Salida) r, "Subido.");
            refrescar();
        }));
        traer.addActionListener(e -> trabajar("Trayendo de GitHub…", () -> git.traer(), r -> {
            avisar((Git.Salida) r, "Al día.");
            refrescar();
        }));
        publicar.addActionListener(e -> publicar(false));
        JButton enGithub = new JButton("Abrir web");
        enGithub.setToolTipText("Abre el repositorio en GitHub");
        enGithub.addActionListener(e -> trabajar("Abriendo GitHub…", () -> git.abrirEnGithub(false),
                r -> avisar((Git.Salida) r, "Abierto en el navegador.")));
        JButton pr = new JButton("Pull request");
        pr.addActionListener(e -> trabajar("Preparando el pull request…", () -> git.abrirEnGithub(true),
                r -> avisar((Git.Salida) r, "Completa el pull request en el navegador.")));

        lista.setBackground(TemaInterfaz.FONDO);
        lista.setFixedCellHeight(26);
        lista.setCellRenderer((l, c, index, selected, focus) -> fila(c, selected));
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int i = lista.locationToIndex(e.getPoint());
                if (i < 0 || !lista.getCellBounds(i, i).contains(e.getPoint())) {
                    return;
                }
                Git.Cambio c = modelo.get(i);
                if (SwingUtilities.isLeftMouseButton(e) && e.getX() < 30) {
                    alternar(c);
                } else if (e.getClickCount() == 2) {
                    verCambios(c);
                } else if (e.getClickCount() == 1 && SwingUtilities.isLeftMouseButton(e)) {
                    abrir(c);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                menu(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                menu(e);
            }
        });
        lista.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "codice-marcar");
        lista.getActionMap().put("codice-marcar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                Git.Cambio c = lista.getSelectedValue();
                if (c != null) {
                    alternar(c);
                }
            }
        });
        JScrollPane scrollLista = new JScrollPane(lista);
        scrollLista.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, TemaInterfaz.LINEA));
        scrollLista.getViewport().setBackground(TemaInterfaz.FONDO);

        JPanel arriba = new JPanel(new BorderLayout(0, 4));
        arriba.setOpaque(false);
        arriba.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
        JLabel titulo = new JLabel("Qué cambiaste");
        titulo.setForeground(TemaInterfaz.TENUE);
        arriba.add(titulo, BorderLayout.NORTH);
        arriba.add(scrollMensaje, BorderLayout.CENTER);
        sugerir.setToolTipText("Propone un mensaje estilo Conventional Commits según lo que marcaste");
        sugerir.putClientProperty("JButton.buttonType", "roundRect");
        sugerir.setFocusable(false);
        sugerir.addActionListener(e -> sugerirMensaje());
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        acciones.setOpaque(false);
        acciones.add(sugerir);
        acciones.add(commit);
        JPanel bajoMensaje = new JPanel(new BorderLayout());
        bajoMensaje.setOpaque(false);
        bajoMensaje.add(ayuda, BorderLayout.WEST);
        bajoMensaje.add(acciones, BorderLayout.EAST);
        consejos.setVisible(false);
        consejos.setFont(consejos.getFont().deriveFont(11f));
        consejos.setForeground(TemaInterfaz.AVISO);
        consejos.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 0));
        bajoMensaje.add(consejos, BorderLayout.SOUTH);
        arriba.add(bajoMensaje, BorderLayout.SOUTH);

        sincronia = new JPanel(new GridLayout(0, 2, 6, 6));
        sincronia.setOpaque(false);
        sincronia.add(traer);
        sincronia.add(subir);
        sincronia.add(enGithub);
        sincronia.add(pr);
        JButton resumen = new JButton("✉ Resumen semanal…");
        resumen.setToolTipText("Tus commits, horas y entregas de la semana, listos como borrador de correo");
        resumen.addActionListener(e -> host.resumenSemanal());
        JPanel abajo = new JPanel(new BorderLayout(0, 6));
        abajo.setOpaque(false);
        abajo.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        abajo.add(publicar, BorderLayout.NORTH);
        abajo.add(sincronia, BorderLayout.CENTER);
        abajo.add(resumen, BorderLayout.SOUTH);

        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.add(arriba, BorderLayout.NORTH);
        p.add(scrollLista, BorderLayout.CENTER);
        p.add(abajo, BorderLayout.SOUTH);
        return p;
    }

    private JComponent fila(Git.Cambio c, boolean selected) {
        JPanel celda = new JPanel(new BorderLayout(8, 0));
        celda.setOpaque(true);
        celda.setBackground(selected ? TemaInterfaz.MARCA : TemaInterfaz.FONDO);
        celda.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        JLabel marca = new JLabel(elegidos.contains(c.ruta()) ? "☑" : "☐");
        marca.setForeground(elegidos.contains(c.ruta()) ? TemaInterfaz.ACENTO : TemaInterfaz.TENUE);
        String ruta = c.ruta();
        int barra = ruta.lastIndexOf('/');
        String nombre = barra >= 0 ? ruta.substring(barra + 1) : ruta;
        String carpeta = barra >= 0 ? ruta.substring(0, barra) : "";
        JLabel texto = new JLabel("<html>" + Html.escapar(nombre) + (carpeta.isEmpty() ? ""
                : " <font color='#" + Html.hex(TemaInterfaz.TENUE) + "'>" + Html.escapar(carpeta) + "</font>") + "</html>");
        texto.setForeground(TemaInterfaz.TEXTO);
        texto.setToolTipText(ruta + " · " + c.etiqueta());
        JLabel letra = new JLabel(c.letra());
        letra.setToolTipText(c.etiqueta());
        letra.setForeground(switch (c.etiqueta()) {
            case "nuevo", "agregado" -> TemaInterfaz.EXITO;
            case "borrado", "conflicto" -> TemaInterfaz.PELIGRO;
            default -> TemaInterfaz.AVISO;
        });
        celda.add(marca, BorderLayout.WEST);
        celda.add(texto, BorderLayout.CENTER);
        celda.add(letra, BorderLayout.EAST);
        return celda;
    }

    private void menu(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int i = lista.locationToIndex(e.getPoint());
        if (i < 0) {
            return;
        }
        lista.setSelectedIndex(i);
        Git.Cambio c = modelo.get(i);
        JPopupMenu m = new JPopupMenu();
        JMenuItem abrirItem = new JMenuItem("Abrir archivo");
        abrirItem.addActionListener(a -> abrir(c));
        JMenuItem ver = new JMenuItem("Ver cambios");
        ver.addActionListener(a -> verCambios(c));
        JMenuItem marcarTodo = new JMenuItem("Marcar todos");
        marcarTodo.addActionListener(a -> {
            for (int k = 0; k < modelo.size(); k++) {
                elegidos.add(modelo.get(k).ruta());
            }
            botones();
        });
        JMenuItem desmarcar = new JMenuItem("Desmarcar todos");
        desmarcar.addActionListener(a -> {
            elegidos.clear();
            botones();
        });
        m.add(abrirItem);
        m.add(ver);
        m.addSeparator();
        m.add(marcarTodo);
        m.add(desmarcar);
        m.show(lista, e.getX(), e.getY());
    }

    private void alternar(Git.Cambio c) {
        if (!elegidos.remove(c.ruta())) {
            elegidos.add(c.ruta());
        }
        botones();
    }

    private void abrir(Git.Cambio c) {
        Path archivo = git.carpeta().resolve(c.ruta()).normalize();
        if (archivo.startsWith(git.carpeta()) && java.nio.file.Files.isRegularFile(archivo)) {
            host.abrir(archivo);
        }
    }

    private void verCambios(Git.Cambio c) {
        trabajar(null, () -> git.diff(c), r -> {
            Git.Salida s = (Git.Salida) r;
            String texto = s.texto().isBlank() ? "Sin diferencias." : s.texto();
            String nombre = c.ruta().substring(c.ruta().lastIndexOf('/') + 1);
            host.mostrarTexto(nombre + ".diff", texto);
        });
    }

    /** Llena el mensaje con una propuesta estilo Conventional Commits y muestra los consejos. */
    void sugerirMensaje() {
        if (git == null || trabajando) {
            return;
        }
        List<Git.Cambio> marcados = new ArrayList<>();
        for (int i = 0; i < modelo.size(); i++) {
            if (elegidos.contains(modelo.get(i).ruta())) {
                marcados.add(modelo.get(i));
            }
        }
        Git actual = git;
        String ramaActual = estado.rama();
        String tarea = host.tareaActiva();
        trabajar(null, () -> SugerenciaCommit.sugerir(actual.conLineas(marcados), ramaActual, tarea), r -> {
            SugerenciaCommit.Sugerencia s = (SugerenciaCommit.Sugerencia) r;
            if (!marcados.isEmpty()) {
                mensaje.setText(s.mensaje());
                mensaje.setCaretPosition(s.encabezado().length());
                mensaje.requestFocusInWindow();
            }
            mostrarConsejos(s.avisos());
        });
    }

    private void mostrarConsejos(List<String> avisos) {
        if (avisos.isEmpty()) {
            consejos.setVisible(false);
            consejos.setText("");
        } else {
            StringBuilder b = new StringBuilder("<html><div style='width:230px'>");
            for (String a : avisos) {
                b.append("◆ ").append(Html.escapar(a)).append("<br>");
            }
            consejos.setText(b.append("</div></html>").toString());
            consejos.setVisible(true);
        }
        revalidate();
    }

    /** El texto del mensaje, para las pruebas. */
    String mensaje() {
        return mensaje.getText();
    }

    private void hacerCommit() {
        if (git == null || trabajando) {
            return;
        }
        List<String> rutas = new ArrayList<>();
        for (int i = 0; i < modelo.size(); i++) {
            if (elegidos.contains(modelo.get(i).ruta())) {
                rutas.add(modelo.get(i).ruta());
            }
        }
        String texto = mensaje.getText();
        if (texto.isBlank()) {
            avisar(new Git.Salida(1, "Escribe qué cambiaste, en una frase."), "");
            mensaje.requestFocusInWindow();
            return;
        }
        trabajar("Haciendo el commit…", () -> git.commit(texto, rutas), r -> {
            Git.Salida s = (Git.Salida) r;
            avisar(s, "Commit hecho con " + rutas.size() + (rutas.size() == 1 ? " archivo." : " archivos."));
            if (s.ok()) {
                mensaje.setText("");
                mostrarConsejos(List.of());
            }
            refrescar();
        });
    }

    private void publicar(boolean crearAntes) {
        String sugerido = git.carpeta().getFileName() == null ? "proyecto"
                : git.carpeta().getFileName().toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+", "-");
        JTextField nombre = new JTextField(sugerido, 22);
        JRadioButton privado = new JRadioButton("Privado (solo tú)", true);
        JRadioButton publico = new JRadioButton("Público (lo ve cualquiera)");
        ButtonGroup grupo = new ButtonGroup();
        grupo.add(privado);
        grupo.add(publico);
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 6));
        p.add(new JLabel("Nombre del repositorio en GitHub"));
        p.add(nombre);
        p.add(privado);
        p.add(publico);
        p.add(new JLabel("<html><small>Se crea en tu cuenta y se suben los commits que ya tengas.</small></html>"));
        if (JOptionPane.showConfirmDialog(this, p, "Publicar en GitHub", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || nombre.getText().isBlank()) {
            return;
        }
        String n = nombre.getText().trim();
        boolean esPublico = publico.isSelected();
        trabajar("Publicando en GitHub…", () -> {
            if (crearAntes) {
                Git.Salida init = git.iniciar();
                if (!init.ok()) {
                    return init;
                }
            }
            Git.Estado e = git.estado();
            if (e.cambios().isEmpty() && !git.git("rev-parse", "HEAD").ok()) {
                return new Git.Salida(1, "No hay nada que publicar todavía: crea un archivo y haz un commit.");
            }
            if (!git.git("rev-parse", "HEAD").ok()) {
                List<String> todo = new ArrayList<>();
                for (Git.Cambio c : e.cambios()) {
                    todo.add(c.ruta());
                }
                Git.Salida primero = git.commit("Primer commit", todo);
                if (!primero.ok()) {
                    return primero;
                }
            }
            return git.publicar(n, esPublico);
        }, r -> {
            avisar((Git.Salida) r, "Publicado en GitHub.");
            refrescar();
        });
    }

    private void iniciarSesion() {
        if (git == null) {
            return;
        }
        nota.setText("Abriendo el navegador…");
        Git actual = git;
        new SwingWorker<Git.Salida, String>() {
            @Override
            protected Git.Salida doInBackground() throws Exception {
                Process p = actual.iniciarSesion(codigo -> publish(codigo));
                if (!p.waitFor(10, java.util.concurrent.TimeUnit.MINUTES)) {
                    p.destroyForcibly();
                    return new Git.Salida(124, "Se acabó el tiempo para iniciar sesión.");
                }
                if (p.exitValue() != 0) {
                    return new Git.Salida(p.exitValue(), "No se completó el inicio de sesión.");
                }
                return actual.enlazarGitConGh();
            }

            @Override
            protected void process(List<String> codigos) {
                String codigo = codigos.get(codigos.size() - 1);
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(codigo), null);
                JOptionPane.showMessageDialog(PanelGit.this,
                        "<html>En el navegador pega este código (ya está copiado):<br><br>"
                                + "<font size='+2'><b>" + codigo + "</b></font><br><br>"
                                + "Cuando GitHub diga que listo, vuelve a Códice.</html>",
                        "Iniciar sesión en GitHub", JOptionPane.INFORMATION_MESSAGE);
            }

            @Override
            protected void done() {
                try {
                    avisar(get(), "Sesión iniciada.");
                } catch (Exception e) {
                    avisar(new Git.Salida(1, String.valueOf(e.getMessage())), "");
                }
                cuentaLeida = false;
                refrescar();
            }
        }.execute();
    }

    /** Corre trabajo de git en segundo plano y después vuelve a la pantalla. */
    private void trabajar(String aviso, Supplier<Object> tarea, java.util.function.Consumer<Object> despues) {
        if (aviso != null) {
            if (trabajando) {
                return;
            }
            trabajando = true;
            nota.setForeground(TemaInterfaz.TENUE);
            nota.setText(aviso);
            botones();
        }
        new SwingWorker<Object, Void>() {
            @Override
            protected Object doInBackground() {
                return tarea.get();
            }

            @Override
            protected void done() {
                if (aviso != null) {
                    trabajando = false;
                }
                try {
                    despues.accept(get());
                } catch (Exception e) {
                    avisar(new Git.Salida(1, String.valueOf(e.getMessage())), "");
                }
                botones();
            }
        }.execute();
    }

    private void avisar(Git.Salida s, String bien) {
        if (s.ok()) {
            nota.setForeground(TemaInterfaz.EXITO);
            nota.setText(bien);
        } else {
            nota.setForeground(TemaInterfaz.PELIGRO);
            nota.setText("<html>" + Html.escapar(traducir(s.motivo())) + "</html>");
        }
    }

    /** Los errores más comunes de git, dichos en simple. */
    static String traducir(String motivo) {
        String m = motivo.toLowerCase(Locale.ROOT);
        if (m.contains("non-fast-forward") || m.contains("fetch first") || m.contains("rejected")) {
            return "GitHub tiene cambios que tú no. Usa «Traer» y después «Subir».";
        }
        if (m.contains("not possible to fast-forward") || m.contains("diverged")) {
            return "Tu rama y la de GitHub se separaron. Resuélvelo en la consola con: git pull --rebase";
        }
        if (m.contains("authentication") || m.contains("could not read username") || m.contains("permission denied")
                || m.contains("403")) {
            return "GitHub no te reconoce. Usa «Iniciar sesión en GitHub».";
        }
        if (m.contains("name already exists")) {
            return "Ya tienes un repositorio con ese nombre en GitHub. Elige otro.";
        }
        if (m.contains("please tell me who you are") || m.contains("user.email")) {
            return "Falta tu nombre en git. En la consola: git config --global user.name \"Tu Nombre\" "
                    + "y git config --global user.email tu@correo.com";
        }
        if (m.contains("nothing to commit") || m.contains("no changes added")) {
            return "No hay cambios en los archivos marcados.";
        }
        if (m.contains("could not resolve host") || m.contains("unable to access")) {
            return "No hay conexión con GitHub. Revisa internet.";
        }
        return motivo;
    }

    private void botones() {
        boolean libre = !trabajando && git != null;
        commit.setEnabled(libre && !elegidos.isEmpty());
        sugerir.setEnabled(libre && !elegidos.isEmpty());
        commit.setText(elegidos.isEmpty() ? "Commit" : "Commit (" + elegidos.size() + ")");
        subir.setEnabled(libre && conOrigin);
        traer.setEnabled(libre && conOrigin);
        publicar.setEnabled(libre);
        lista.repaint();
    }

    void pintar() {
        setBackground(TemaInterfaz.FONDO);
        rama.setForeground(TemaInterfaz.TEXTO);
        rama.setFont(rama.getFont().deriveFont(java.awt.Font.BOLD));
        cuenta.setForeground(TemaInterfaz.TENUE);
        cuenta.setFont(cuenta.getFont().deriveFont(11f));
        sinRepoTexto.setForeground(TemaInterfaz.TENUE);
        lista.setBackground(TemaInterfaz.FONDO);
        mensaje.setBackground(TemaInterfaz.ELEVADO);
        mensaje.setForeground(TemaInterfaz.TEXTO);
        mensaje.setCaretColor(TemaInterfaz.TEXTO);
        nota.setForeground(TemaInterfaz.TENUE);
    }

    private JComponent vacio(String texto) {
        JLabel l = new JLabel("<html>" + Html.escapar(texto) + "</html>");
        l.setForeground(TemaInterfaz.TENUE);
        l.setVerticalAlignment(JLabel.TOP);
        l.setBorder(BorderFactory.createEmptyBorder(16, 14, 16, 14));
        return l;
    }

    private static JComponent espacio() {
        JPanel p = new JPanel(new FlowLayout());
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(10, 10));
        p.setPreferredSize(new Dimension(10, 10));
        return p;
    }


}
