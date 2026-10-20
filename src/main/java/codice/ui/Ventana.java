package codice.ui;

import codice.comun.ArchivoSeguro;
import codice.Ajustes;
import codice.Atajos;
import codice.Teclado;
import codice.TemaInterfaz;
import codice.complementos.Gestor;
import codice.donacion.Donacion;
import codice.editor.Detector;
import codice.editor.IndiceProyecto;
import codice.editor.IndiceSimbolos;
import codice.editor.Ejecutable;
import codice.editor.Lenguaje;
import codice.editor.NombreArchivo;
import codice.editor.NuevoProyecto;
import codice.editor.Oficio;
import codice.editor.Simbolos;
import codice.editor.TextoArchivo;
import codice.tiempo.Almacen;
import codice.tiempo.Cronometro;
import codice.notas.Cuaderno;
import codice.desafios.Progreso;
import codice.ia.Completar;
import codice.ia.MotorLocal;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import org.fife.ui.rtextarea.RTextAreaEditorKit;

/** Ventana principal: barra lateral, pestañas, mapa, búsqueda y consola. */
public final class Ventana implements Documento.Oyente, BarraLateral.Apertura, Paleta.Host, PanelGit.Host {
    private final Ajustes ajustes;
    private final JFrame frame = new JFrame("Códice");
    private final List<Documento> documentos = new ArrayList<>();
    private final JTabbedPane pestanas = new JTabbedPane();
    private final CardLayout cartas = new CardLayout();
    private final JPanel pila = new JPanel(cartas);
    private final BarraEstado estado = new BarraEstado();
    private final BarraBusqueda busqueda;
    private final Consola consola = new Consola();
    private final Gestor complementos = Gestor.enCasa();
    private final BarraLateral barra;
    private final CardLayout cartasLado = new CardLayout();
    private final JPanel lateral = new JPanel(cartasLado);
    private final BarraActividad actividad = new BarraActividad();
    private String ladoActual = "archivos";
    private final PanelGit panelGit;
    private final Tablero tablero;
    private final Notificaciones notificaciones = new Notificaciones();
    private final ServicioResumen resumen;
    private final ServicioPizarra pizarra = new ServicioPizarra(notificaciones, () -> mostrarPizarra(),
            () -> mostrarEquipo("mensajes"));
    private PanelEquipo equipo;
    private final Aviso aviso = new Aviso();
    private final JSplitPane division;
    private Bienvenida bienvenida;
    private JPanel columna;
    private JPanel sur;
    private Path carpeta;
    private List<Path> archivos = List.of();
    private SwingWorker<List<Path>, Void> indexado;
    private final IndiceSimbolos simbolos = new IndiceSimbolos();
    private final ServicioTiempo tiempo;
    private final Donacion.Datos apoyo = Donacion.cargar();
    private final Cronometro cronometro = new Cronometro();
    private Cuaderno cuaderno;
    private Progreso progresoDesafios;
    private final FranjaPulso franja;
    private final java.util.Set<Path> abriendo = new java.util.HashSet<>();
    private int correlativo = 1;
    private int anchoBarra = 248;

    private final Teclado teclado;
    private List<Teclado.Orden> ordenes = List.of();

    public Ventana(Ajustes ajustes) {
        this.ajustes = ajustes;
        this.teclado = ajustes.suspendido() ? Teclado.enMemoria() : Teclado.deUsuario();
        this.tiempo = new ServicioTiempo(ajustes.suspendido() ? Almacen.enMemoria() : Almacen.deUsuario(),
                notificaciones, () -> SwingUtilities.invokeLater(() -> mostrarTiempo(0)));
        this.resumen = new ServicioResumen(frame, ajustes, tiempo, notificaciones, () -> carpeta);
        this.franja = new FranjaPulso(tiempo, () -> mostrarTiempo(0));
        franja.setVisible(ajustes.franja());

        if (ajustes.aprender()) {
            MotorLocal.unico().encender();
        }
        busqueda = new BarraBusqueda(this::activo);
        barra = new BarraLateral(this);
        bienvenida = new Bienvenida(new Bienvenida.Acciones() {
            @Override
            public void carpeta() {
                pedirCarpeta();
            }

            @Override
            public void archivo() {
                pedirArchivo();
            }

            @Override
            public void nuevo() {
                nuevoArchivo();
            }

            @Override
            public void proyecto() {
                nuevoProyecto(false);
            }

            @Override
            public void proyectoVacio() {
                nuevoProyecto(true);
            }

            @Override
            public void paleta() {
                Paleta.mostrar(frame, Ventana.this, "");
            }

            @Override
            public void comandos() {
                Paleta.mostrar(frame, Ventana.this, ">");
            }

            @Override
            public void buscar() {
                busqueda.mostrar();
            }

            @Override
            public void consola() {
                alternarConsola();
            }

            @Override
            public void complementos() {
                mostrarComplementos();
            }

            @Override
            public void oficio() {
                elegirOficio();
            }

            @Override
            public void apoyo() {
                mostrarApoyo();
            }

            @Override
            public void sala() {
                mostrarSala();
            }

            @Override
            public void clonar() {
                clonarProyecto();
            }

            @Override
            public void lenguajes() {
                elegirLenguajeInicio();
            }

            @Override
            public void docker() {
                mostrarGuias("docker");
            }

            @Override
            public void patrones() {
                mostrarArquitectura();
            }

            @Override
            public void guias() {
                mostrarGuias(null);
            }
        });
        pestanas.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        pestanas.setBackground(TemaInterfaz.FONDO);
        pestanas.putClientProperty("JTabbedPane.tabClosable", true);
        pestanas.putClientProperty("JTabbedPane.tabCloseCallback",
                (BiConsumer<JTabbedPane, Integer>) (panel, indice) -> cerrarIndice(indice));
        pestanas.addChangeListener(e -> alCambiarPestaña());
        pila.setOpaque(true);
        pila.setBackground(TemaInterfaz.EDITOR);
        pila.add(bienvenida, "bienvenida");
        pila.add(pestanas, "editor");
        cartas.show(pila, "bienvenida");

        columna = new JPanel(new BorderLayout());
        columna.setBackground(TemaInterfaz.EDITOR);
        columna.add(aviso, BorderLayout.NORTH);
        columna.add(pila, BorderLayout.CENTER);
        columna.add(busqueda, BorderLayout.SOUTH);

        panelGit = new PanelGit(this);
        lateral.add(barra, "archivos");
        lateral.add(panelGit, "github");
        lateral.setBackground(TemaInterfaz.FONDO);
        actividad.agregar(new BarraActividad.Item("archivos", "Archivos (⌘B)", BarraActividad.Dibujo.ARCHIVOS,
                false, () -> mostrarLado("archivos")));
        actividad.agregar(new BarraActividad.Item("buscar", "Ir a archivo (⌘P)", BarraActividad.Dibujo.BUSCAR,
                false, () -> Paleta.mostrar(frame, this, "")));
        actividad.agregar(new BarraActividad.Item("github", "GitHub: cambios y commit (⌘⇧G)",
                BarraActividad.Dibujo.RAMA, false, () -> mostrarLado("github")));
        actividad.agregar(new BarraActividad.Item("pizarra", "Pizarra Scrum (⌘⇧B)", BarraActividad.Dibujo.PIZARRA,
                false, this::mostrarPizarra));
        actividad.agregar(new BarraActividad.Item("equipo", "Equipo: mensajes y avisos (⌘⇧E)",
                BarraActividad.Dibujo.EQUIPO, false, this::alternarEquipo));
        actividad.agregar(new BarraActividad.Item("ejecutar", "Ejecutar archivo (⌘R)", BarraActividad.Dibujo.EJECUTAR,
                false, this::ejecutarArchivo));
        actividad.agregar(new BarraActividad.Item("complementos", "Complementos (⌘⇧X)",
                BarraActividad.Dibujo.COMPLEMENTOS, false, this::mostrarComplementos));
        actividad.agregar(new BarraActividad.Item("musica", "Sala de música", BarraActividad.Dibujo.MUSICA, true,
                () -> mostrarSala()));
        actividad.agregar(new BarraActividad.Item("cronometro", "Cronómetro", BarraActividad.Dibujo.CRONOMETRO, true,
                this::mostrarCronometro));
        actividad.agregar(new BarraActividad.Item("notas", "Notas", BarraActividad.Dibujo.NOTAS, true, this::mostrarCuaderno));
        actividad.agregar(new BarraActividad.Item("desafios", "Desafíos de programación", BarraActividad.Dibujo.DESAFIOS, true,
                this::mostrarDesafios));
        actividad.agregar(new BarraActividad.Item("guias", "Guías paso a paso: Docker, AWS y más", BarraActividad.Dibujo.GUIAS,
                true, this::mostrarGuias));
        if (apoyo.hayAlgo()) {
            actividad.agregar(new BarraActividad.Item("donar", "Apoyar a Códice", BarraActividad.Dibujo.DONAR, true,
                    this::mostrarApoyo));
        }
        actividad.agregar(new BarraActividad.Item("ajustes", "Configuración (⌘,)", BarraActividad.Dibujo.AJUSTES, true,
                this::mostrarAjustes));
        actividad.estilo(BarraActividad.Estilo.valueOf(ajustes.estiloBarra().toUpperCase(java.util.Locale.ROOT)));
        division = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lateral, columna);
        division.setContinuousLayout(true);
        division.setDividerSize(1);
        division.setBorder(null);
        division.setResizeWeight(0);
        division.setBackground(TemaInterfaz.LINEA);

        sur = new JPanel(new BorderLayout());
        sur.setOpaque(true);
        sur.setBackground(TemaInterfaz.FONDO);
        sur.add(consola, BorderLayout.CENTER);
        tablero = new Tablero(new Tablero.Host() {
            @Override
            public int fuente() {
                return ajustes.fuente();
            }

            @Override
            public void fuente(int puntos) {
                cambiarFuente(puntos - ajustes.fuente());
            }

            @Override
            public void tema(int paso) {
                cambiarTema(paso);
            }

            @Override
            public boolean sinGuardar() {
                for (Documento documento : documentos) {
                    if (documento.sucio) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public int porSubir() {
                return panelGit.porSubir();
            }

            @Override
            public int cambiosGit() {
                return panelGit.cambios();
            }

            @Override
            public boolean iaActiva() {
                return ajustes.aprender() && MotorLocal.unico().activo();
            }
        });
        tablero.setVisible(ajustes.tablero());
        estado.usar(notificaciones);
        // Cada tecla en esta ventana enciende las luces del tablero.
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (e instanceof KeyEvent k && k.getID() == KeyEvent.KEY_TYPED && tablero.isShowing()
                    && SwingUtilities.getWindowAncestor(k.getComponent()) == frame) {
                tablero.tecla(k.getKeyChar());
            }
        }, java.awt.AWTEvent.KEY_EVENT_MASK);
        JPanel abajo = new JPanel(new BorderLayout());
        abajo.add(tablero, BorderLayout.NORTH);
        abajo.add(estado, BorderLayout.SOUTH);
        sur.add(abajo, BorderLayout.SOUTH);

        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        ordenes = crearOrdenes();
        frame.setJMenuBar(menu());
        frame.setContentPane(new JPanel(new BorderLayout()));
        frame.getContentPane().setBackground(TemaInterfaz.FONDO);
        equipo = new PanelEquipo(pizarra, notificaciones, this::mostrarPizarra, this::alternarEquipo);
        equipo.setVisible(ajustes.equipo() && !ajustes.suspendido());
        estado.alTocarCampana(() -> mostrarEquipo("avisos"));
        JPanel centro = new JPanel(new BorderLayout());
        centro.add(actividad, BorderLayout.WEST);
        centro.add(division, BorderLayout.CENTER);
        centro.add(equipo, BorderLayout.EAST);
        frame.add(franja, BorderLayout.NORTH);
        frame.add(centro, BorderLayout.CENTER);
        // Al volver a Códice (por ejemplo, después de usar la terminal) el panel se pone al día.
        frame.addWindowFocusListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowGainedFocus(java.awt.event.WindowEvent e) {
                if (gitVisible()) {
                    panelGit.refrescar();
                }
            }
        });
        frame.add(sur, BorderLayout.SOUTH);
        frame.setMinimumSize(new java.awt.Dimension(860, 520));
        Image icono = icono();
        frame.setIconImage(icono);
        try {
            if (Taskbar.isTaskbarSupported()) {
                Taskbar.getTaskbar().setIconImage(icono);
            }
        } catch (UnsupportedOperationException | SecurityException ignored) {
            // El dock del sistema se queda con el icono de Java.
        }
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (cerrarSiPuede()) {
                    tiempo.cerrar();
                    System.exit(0);
                }
            }
        });
        estado.alElegirLenguaje(this::fijarLenguaje);
        estado.alCiclarEspacios(this::ciclarEspacios);
        estado.alCiclarFin(this::ciclarFin);
        instalarSoltar();
        estado.apoyo(apoyo.hayAlgo() ? this::mostrarApoyo : null);
        bienvenida.apoyo(apoyo.hayAlgo());
        Timer avisoApoyo = new Timer(10 * 60_000, e -> revisarApoyo());
        avisoApoyo.setInitialDelay(45_000);
        avisoApoyo.start();
        resumen.iniciar();
        conectarSala();
        Timer comunidad = new Timer(25_000, e -> ofrecerContarInstalacion());
        comunidad.setRepeats(false);
        comunidad.start();
        estado.mostrar(null, null);
        TemaInterfaz.alCambiar(this::repintar);
    }

    public void mostrar() {
        int[] bounds = ajustes.ventana();
        if (bounds != null && bounds[2] >= 860 && bounds[3] >= 520) {
            frame.setBounds(bounds[0], bounds[1], bounds[2], bounds[3]);
        } else {
            frame.setSize(1240, 780);
            frame.setLocationRelativeTo(null);
        }
        frame.setVisible(true);
        division.setDividerLocation(ajustes.barra() ? anchoBarra : 0);
        actividad.activo(ajustes.barra() ? ladoActual : "");
    }

    public JFrame marco() {
        return frame;
    }

    public boolean cerrarSiPuede() {
        for (Documento documento : new ArrayList<>(documentos)) {
            if (!confirmar(documento)) {
                return false;
            }
        }
        if (frame.isDisplayable()) {
            ajustes.ventana(frame.getX(), frame.getY(), frame.getWidth(), frame.getHeight());
        }
        consola.detener();
        Sala.cerrar();
        documentos.forEach(Documento::cerrar);
        frame.dispose();
        return true;
    }

    public void restaurarCarpeta() {
        Path recordada = ajustes.carpeta();
        if (recordada != null) {
            abrirCarpeta(recordada);
        }
    }

    public void abrirRuta(Path ruta) {
        if (ruta == null) {
            return;
        }
        Path absoluta = ruta.toAbsolutePath().normalize();
        if (Files.isDirectory(absoluta)) {
            abrirCarpeta(absoluta);
        } else if (Files.isRegularFile(absoluta)) {
            if (carpeta == null) {
                abrirCarpeta(absoluta.getParent());
            }
            abrirArchivo(absoluta);
        }
    }

    Documento activo() {
        int indice = pestanas.getSelectedIndex();
        if (indice < 0 || indice >= documentos.size()) {
            return null;
        }
        return documentos.get(indice);
    }

    /** Texto corto para la comprobación de pantalla: lenguaje y etiqueta. */
    public String etiquetaActiva() {
        Documento documento = activo();
        if (documento == null) {
            return "";
        }
        return documento.lenguaje.name() + "|" + documento.lenguaje.etiqueta(documento.ruta);
    }

    @Override
    public void abrir(Path archivo) {
        abrirArchivo(archivo);
    }

    @Override
    public void pedirCarpeta() {
        Path elegida = Selectores.carpeta(frame, carpeta);
        if (elegida != null) {
            abrirCarpeta(elegida);
        }
    }

    @Override
    public List<Path> archivos() {
        return archivos;
    }

    @Override
    public Path carpeta() {
        return carpeta;
    }

    @Override
    public void irALinea(int linea) {
        Documento documento = activo();
        if (documento != null) {
            documento.irALinea(linea);
        }
    }

    @Override
    public List<Simbolos.Simbolo> simbolosActivos() {
        Documento documento = activo();
        return documento == null ? List.of() : documento.simbolos();
    }

    @Override
    public List<IndiceSimbolos.Ubicacion> simbolosProyecto(String consulta) {
        return simbolos.buscar(consulta, 100);
    }

    @Override
    public List<IndiceSimbolos.Ubicacion> definiciones(String nombre) {
        Documento documento = activo();
        List<IndiceSimbolos.Ubicacion> salida = new ArrayList<>();
        Path propia = documento == null ? null : documento.ruta;
        if (documento != null) {
            for (Simbolos.Simbolo s : Simbolos.buscar(documento.simbolos(), nombre)) {
                salida.add(new IndiceSimbolos.Ubicacion(propia, s));
            }
        }
        // El índice puede tener una versión vieja del archivo abierto: de ese solo vale lo que se lee en vivo.
        for (IndiceSimbolos.Ubicacion u : simbolos.definiciones(nombre, documento == null ? null : documento.lenguaje)) {
            if (propia == null || !propia.equals(u.ruta())) {
                salida.add(u);
            }
        }
        return salida;
    }

    @Override
    public void abrirEn(Path ruta, int linea) {
        Documento documento = activo();
        if (ruta == null || (documento != null && ruta.equals(documento.ruta))) {
            irALinea(linea);
            return;
        }
        abrirArchivo(ruta, () -> irALinea(linea));
    }

    /** F12: salta a donde se define lo que está bajo el cursor; si hay varios sitios, deja elegir. */
    private void irADefinicion() {
        Documento documento = activo();
        if (documento == null) {
            return;
        }
        String nombre = documento.palabraBajoElCursor();
        if (nombre.isEmpty()) {
            avisar("Pon el cursor sobre un nombre para ir a su definición");
            return;
        }
        List<IndiceSimbolos.Ubicacion> encontradas = definiciones(nombre);
        if (encontradas.isEmpty()) {
            avisar("No encuentro la definición de «" + nombre + "»");
        } else if (encontradas.size() == 1) {
            IndiceSimbolos.Ubicacion u = encontradas.get(0);
            abrirEn(u.ruta(), u.simbolo().linea() + 1);
        } else {
            Paleta.mostrar(frame, this, "=" + nombre);
        }
    }

    private void avisar(String mensaje) {
        estado.aviso(mensaje, () -> estado.mostrar(activo(), carpeta));
    }

    @Override
    public List<Paleta.Comando> comandos() {
        List<Paleta.Comando> lista = new ArrayList<>();
        for (Teclado.Orden orden : ordenes) {
            lista.add(new Paleta.Comando(orden.nombre().replace("…", ""), teclado.tecla(orden), orden.accion()));
        }
        for (Teclado.Propio propio : teclado.propios()) {
            lista.add(new Paleta.Comando("Mi comando: " + propio.nombre(), propio.tecla(), () -> correrPropio(propio)));
        }
        for (Gestor.PlantillaLista plantilla : complementos.plantillas()) {
            lista.add(new Paleta.Comando("Plantilla: " + plantilla.titulo(), () -> abrirPlantilla(plantilla)));
        }
        return lista;
    }

    /** Todos los comandos con atajo. El menú, la paleta y el editor leen de aquí. */
    private List<Teclado.Orden> crearOrdenes() {
        List<Teclado.Orden> o = new ArrayList<>();
        o.add(orden("archivo.nuevo", "Nuevo archivo", Atajos.tecla(KeyEvent.VK_N, false), this::nuevoArchivo));
        o.add(orden("archivo.proyecto", "Nuevo proyecto…", Atajos.tecla(KeyEvent.VK_N, true),
                () -> nuevoProyecto(false)));
        o.add(orden("archivo.proyectoVacio", "Nuevo proyecto vacío…", null, () -> nuevoProyecto(true)));
        o.add(orden("archivo.abrir", "Abrir archivo…", Atajos.tecla(KeyEvent.VK_O, false), this::pedirArchivo));
        o.add(orden("archivo.carpeta", "Abrir carpeta…", Atajos.tecla(KeyEvent.VK_O, true), this::pedirCarpeta));
        o.add(orden("archivo.guardar", "Guardar", Atajos.tecla(KeyEvent.VK_S, false), this::guardarActivo));
        o.add(orden("archivo.guardarComo", "Guardar como…", Atajos.tecla(KeyEvent.VK_S, true),
                this::guardarActivoComo));
        o.add(orden("archivo.cerrar", "Cerrar pestaña", Atajos.tecla(KeyEvent.VK_W, false), this::cerrarActiva));
        o.add(orden("archivo.salir", "Salir", Atajos.tecla(KeyEvent.VK_Q, false), this::salir));
        o.add(orden("edicion.deshacer", "Deshacer", Atajos.tecla(KeyEvent.VK_Z, false), this::deshacer));
        o.add(orden("edicion.rehacer", "Rehacer", Atajos.tecla(KeyEvent.VK_Z, true), this::rehacer));
        o.add(orden("edicion.cortar", "Cortar", Atajos.tecla(KeyEvent.VK_X, false),
                () -> sobreActivo(Documento::cortar)));
        o.add(orden("edicion.copiar", "Copiar", Atajos.tecla(KeyEvent.VK_C, false),
                () -> sobreActivo(Documento::copiar)));
        o.add(orden("edicion.pegar", "Pegar", Atajos.tecla(KeyEvent.VK_V, false),
                () -> sobreActivo(Documento::pegar)));
        o.add(orden("edicion.todo", "Seleccionar todo", Atajos.tecla(KeyEvent.VK_A, false),
                () -> sobreActivo(d -> d.area.selectAll())));
        o.add(orden("edicion.comentar", "Comentar línea", Atajos.tecla(KeyEvent.VK_SLASH, false),
                () -> sobreActivo(Documento::alternarComentario)));
        o.add(orden("edicion.duplicar", "Duplicar línea", Atajos.tecla(KeyEvent.VK_D, true),
                () -> sobreActivo(Documento::duplicarLinea)));
        o.add(orden("edicion.borrarLinea", "Borrar línea", Atajos.tecla(KeyEvent.VK_K, true),
                () -> sobreActivo(Documento::borrarLinea)));
        o.add(orden("edicion.subir", "Subir línea", KeyStroke.getKeyStroke(KeyEvent.VK_UP, KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(d -> d.moverLinea(true))));
        o.add(orden("edicion.bajar", "Bajar línea", KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(d -> d.moverLinea(false))));
        o.add(orden("edicion.sangrar", "Aumentar sangría", Atajos.tecla(KeyEvent.VK_CLOSE_BRACKET, false),
                () -> sobreActivo(d -> d.sangrar(true))));
        o.add(orden("edicion.desangrar", "Quitar sangría", Atajos.tecla(KeyEvent.VK_OPEN_BRACKET, false),
                () -> sobreActivo(d -> d.sangrar(false))));
        o.add(orden("edicion.siguiente", "Añadir cursor en la siguiente igual", Atajos.tecla(KeyEvent.VK_D, false),
                () -> sobreActivo(Documento::seleccionarSiguiente)));
        o.add(orden("edicion.todasIguales", "Seleccionar todas las coincidencias", Atajos.tecla(KeyEvent.VK_L, true),
                () -> sobreActivo(Documento::seleccionarTodasIguales)));
        o.add(orden("edicion.cursorArriba", "Añadir cursor arriba",
                KeyStroke.getKeyStroke(KeyEvent.VK_UP, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(Documento::cursorArriba)));
        o.add(orden("edicion.cursorAbajo", "Añadir cursor abajo",
                KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(Documento::cursorAbajo)));
        o.add(orden("edicion.cursoresLineas", "Cursor al final de cada línea seleccionada",
                KeyStroke.getKeyStroke(KeyEvent.VK_I, KeyEvent.ALT_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK),
                () -> sobreActivo(Documento::cursorAlFinalDeLineas)));
        o.add(orden("edicion.par", "Ir al paréntesis pareja", Atajos.tecla(KeyEvent.VK_BACK_SLASH, true),
                () -> sobreActivo(Documento::irAlPar)));
        o.add(orden("edicion.plegar", "Plegar región",
                KeyStroke.getKeyStroke(KeyEvent.VK_OPEN_BRACKET, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(Documento::plegar)));
        o.add(orden("edicion.desplegar", "Desplegar región",
                KeyStroke.getKeyStroke(KeyEvent.VK_CLOSE_BRACKET, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(Documento::desplegar)));
        o.add(orden("edicion.plegarTodo", "Plegar todo", null, () -> sobreActivo(Documento::plegarTodo)));
        o.add(orden("edicion.desplegarTodo", "Desplegar todo", null, () -> sobreActivo(Documento::desplegarTodo)));
        o.add(orden("edicion.plegarComentarios", "Plegar todos los comentarios", null,
                () -> sobreActivo(Documento::plegarComentarios)));
        o.add(orden("edicion.buscar", "Buscar…", Atajos.tecla(KeyEvent.VK_F, false), () -> busqueda.mostrar()));
        o.add(orden("edicion.linea", "Ir a línea…", Atajos.tecla(KeyEvent.VK_G, false),
                () -> Paleta.mostrar(frame, this, ":")));
        o.add(orden("edicion.archivo", "Ir a archivo…", Atajos.tecla(KeyEvent.VK_P, false),
                () -> Paleta.mostrar(frame, this, "")));
        o.add(orden("edicion.simbolo", "Ir a símbolo del archivo…",
                KeyStroke.getKeyStroke(KeyEvent.VK_O, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> Paleta.mostrar(frame, this, "@")));
        o.add(orden("edicion.simboloProyecto", "Ir a símbolo del proyecto…", Atajos.tecla(KeyEvent.VK_T, false),
                () -> Paleta.mostrar(frame, this, "#")));
        o.add(new Teclado.Orden("edicion.definicion", "Ir a la definición", KeyStroke.getKeyStroke(KeyEvent.VK_F12, 0),
                this::irADefinicion,
                List.of(KeyStroke.getKeyStroke(KeyEvent.VK_B, Atajos.MENU | KeyEvent.ALT_DOWN_MASK))));
        o.add(orden("edicion.sugerir", "Sugerir código y fragmentos",
                KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, KeyEvent.ALT_DOWN_MASK), () -> sobreActivo(Documento::sugerir)));
        o.add(orden("edicion.emmet", "Expandir abreviatura Emmet",
                KeyStroke.getKeyStroke(KeyEvent.VK_E, Atajos.MENU | KeyEvent.ALT_DOWN_MASK),
                () -> sobreActivo(Documento::expandirEmmet)));
        o.add(orden("edicion.emmetEnvolver", "Envolver con abreviatura Emmet…", Atajos.tecla(KeyEvent.VK_W, true),
                () -> sobreActivo(Documento::envolverEmmet)));
        o.add(orden("edicion.fragmentos", "Ver fragmentos del lenguaje", null,
                () -> sobreActivo(Documento::fragmentos)));
        o.add(orden("edicion.autocompletado", "Autocompletado sí/no", null, this::alternarAutocompletado));
        o.add(orden("edicion.claveIa", "Clave de la IA…", null, this::pedirClave));
        o.add(orden("edicion.aprendido", "Lo que aprendió Códice…", null, this::mostrarAprendido));
        o.add(orden("vista.barra", "Barra lateral", Atajos.tecla(KeyEvent.VK_B, false), this::alternarBarra));
        o.add(orden("ajustes.abrir", "Configuración…", Atajos.tecla(KeyEvent.VK_COMMA, false), this::mostrarAjustes));
        o.add(orden("notas.abrir", "Notas: mi cuaderno…", null, this::mostrarCuaderno));
        o.add(orden("notas.seleccion", "Guardar la selección en Notas", null, this::seleccionANotas));
        o.add(orden("cronometro.abrir", "Cronómetro…", null, this::mostrarCronometro));
        o.add(orden("guias.abrir", "Guías paso a paso (Docker, AWS…)", null, this::mostrarGuias));
        o.add(orden("desafios.abrir", "Desafíos de programación…", null, this::mostrarDesafios));
        o.add(orden("tiempo.abrir", "Tiempo: pomodoro, notas y valor por hora…",
                KeyStroke.getKeyStroke(KeyEvent.VK_T, Atajos.MENU | KeyEvent.ALT_DOWN_MASK), () -> mostrarTiempo(0)));
        o.add(orden("tiempo.pomodoro", "Pomodoro: iniciar, pausar o continuar",
                KeyStroke.getKeyStroke(KeyEvent.VK_P, Atajos.MENU | KeyEvent.ALT_DOWN_MASK), tiempo::alternarPomodoro));
        o.add(orden("tiempo.nota", "Nueva nota con entrega…", null, () -> mostrarTiempo(1)));
        o.add(orden("vista.franja", "Franja de pulso (tiempo y entregas)", null, this::alternarFranja));
        o.add(orden("arquitectura.abrir", "Arquitectura: patrones de diseño del proyecto…",
                KeyStroke.getKeyStroke(KeyEvent.VK_A, Atajos.MENU | KeyEvent.ALT_DOWN_MASK), this::mostrarArquitectura));
        o.add(orden("radar.abrir", "Radar de calidad…",
                KeyStroke.getKeyStroke(KeyEvent.VK_R, Atajos.MENU | KeyEvent.ALT_DOWN_MASK), this::mostrarRadar));
        o.add(orden("vista.mapa", "Mapa", null, this::alternarMapa));
        o.add(orden("vista.consola", "Consola", Atajos.tecla(KeyEvent.VK_J, false), this::alternarConsola));
        o.add(orden("vista.mas", "Aumentar fuente", Atajos.tecla(KeyEvent.VK_EQUALS, false), () -> cambiarFuente(1)));
        o.add(orden("vista.menos", "Reducir fuente", Atajos.tecla(KeyEvent.VK_MINUS, false), () -> cambiarFuente(-1)));
        o.add(orden("vista.tipografia", "Tipografía: alternar Códice Mono / Códice Script", null,
                this::alternarTipografia));
        o.add(orden("vista.normal", "Fuente normal", Atajos.tecla(KeyEvent.VK_0, false), this::fuenteNormal));
        o.add(orden("vista.tablero", "Tablero retro", null, this::alternarTablero));
        o.add(orden("vista.temaSiguiente", "Tema siguiente", null, () -> cambiarTema(1)));
        o.add(orden("vista.sala", "Sala de música…", null, () -> mostrarSala()));
        o.add(orden("lenguaje.elegir", "Elegir lenguaje y framework…", null, this::elegirOficio));
        o.add(orden("proyecto.lenguaje", "Nuevo proyecto: elige tu lenguaje…", null, this::elegirLenguajeInicio));
        // ⌘⇧K borra la línea, como en VS Code. Los complementos van en ⌘⇧X.
        o.add(orden("complementos", "Complementos…", Atajos.tecla(KeyEvent.VK_X, true), this::mostrarComplementos));
        o.add(orden("pizarra.abrir", "Pizarra Scrum del equipo", Atajos.tecla(KeyEvent.VK_B, true),
                this::mostrarPizarra));
        o.add(orden("equipo.panel", "Panel del equipo", Atajos.tecla(KeyEvent.VK_E, true), this::alternarEquipo));
        o.add(orden("pizarra.sincronizar", "Sincronizar la pizarra", null, pizarra::sincronizar));
        o.add(orden("github.panel", "GitHub: cambios y commit", Atajos.tecla(KeyEvent.VK_G, true), this::mostrarGit));
        o.add(orden("github.sugerir", "GitHub: sugerir mensaje de commit", null, () -> {
            mostrarGit();
            panelGit.sugerirMensaje();
        }));
        o.add(orden("github.resumen", "Resumen semanal por correo…", null, this::resumenSemanal));
        o.add(orden("ejecutar.archivo", "Ejecutar archivo", Atajos.tecla(KeyEvent.VK_R, false), this::ejecutarArchivo));
        o.add(orden("ayuda.comandos", "Comandos", Atajos.tecla(KeyEvent.VK_P, true),
                () -> Paleta.mostrar(frame, this, ">")));
        o.add(orden("ayuda.atajos", "Atajos y mis comandos…", Atajos.tecla(KeyEvent.VK_COMMA, true),
                this::mostrarAtajos));
        o.add(orden("ayuda.apoyo", "Apoyar a Códice…", null, this::mostrarApoyo));
        o.add(orden("ayuda.acerca", "Acerca de Códice", null, this::acerca));
        return o;
    }

    private static Teclado.Orden orden(String id, String nombre, KeyStroke defecto, Runnable accion) {
        return new Teclado.Orden(id, nombre, defecto, accion);
    }

    private Teclado.Orden ordenPorId(String id) {
        for (Teclado.Orden orden : ordenes) {
            if (orden.id().equals(id)) {
                return orden;
            }
        }
        throw new IllegalArgumentException("No hay comando " + id);
    }

    /** Aplica los atajos al menú y a cada editor abierto. Se llama al personalizar. */
    private void aplicarAtajos() {
        frame.setJMenuBar(menu());
        frame.getJMenuBar().revalidate();
        Map<KeyStroke, Runnable> teclas = teclasDelEditor();
        for (Documento documento : documentos) {
            documento.instalarAtajos(teclas);
        }
    }

    /**
     * Las teclas también van al editor: así pisan las que trae RSyntaxTextArea
     * (por ejemplo ⌘D, que allí borraba la línea).
     */
    private Map<KeyStroke, Runnable> teclasDelEditor() {
        Map<KeyStroke, Runnable> mapa = new LinkedHashMap<>();
        for (Teclado.Orden orden : ordenes) {
            KeyStroke tecla = teclado.tecla(orden);
            if (tecla != null) {
                mapa.put(tecla, orden.accion());
            }
        }
        for (Teclado.Propio propio : teclado.propios()) {
            if (propio.tecla() != null) {
                mapa.put(propio.tecla(), () -> correrPropio(propio));
            }
        }
        return mapa;
    }

    @Override
    public String tareaActiva() {
        String id = tiempo.notaActiva();
        if (id == null || id.isEmpty()) {
            return "";
        }
        codice.tiempo.Nota nota = tiempo.almacen().nota(id);
        return nota == null || nota.hecha() ? "" : nota.titulo();
    }

    @Override
    public void resumenSemanal() {
        resumen.mostrar();
    }

    private void mostrarSala() {
        Sala.mostrar(frame, new Sala.Anfitrion() {
            @Override
            public boolean acompanarPomodoro() {
                return ajustes.salaPomodoro();
            }

            @Override
            public void acompanarPomodoro(boolean valor) {
                ajustes.salaPomodoro(valor);
            }
        });
    }

    private codice.tiempo.Pomodoro.Fase faseAnterior = codice.tiempo.Pomodoro.Fase.INACTIVO;

    /** La música marca el botón de la Sala y, si se pidió, sigue al pomodoro: suena en el foco, calla en la pausa. */
    private void conectarSala() {
        codice.sala.Reproductor sala = codice.sala.Reproductor.unico();
        sala.alCambiar(() -> javax.swing.SwingUtilities.invokeLater(() -> actividad.insignia("musica", sala.sonando())));
        tiempo.alCambiar(() -> {
            codice.tiempo.Pomodoro p = tiempo.pomodoro();
            codice.tiempo.Pomodoro.Fase fase = p.corriendo() ? p.fase() : codice.tiempo.Pomodoro.Fase.INACTIVO;
            if (fase == faseAnterior || !ajustes.salaPomodoro()) {
                faseAnterior = fase;
                return;
            }
            faseAnterior = fase;
            if (fase == codice.tiempo.Pomodoro.Fase.FOCO) {
                sala.tocar();
            } else {
                sala.pausar();
            }
        });
    }

    /** Una sola vez, y solo con la web publicada: ¿se puede sumar esta instalación al contador? */
    private void ofrecerContarInstalacion() {
        String web = codice.comunidad.Comunidad.web();
        if (web.isEmpty() || ajustes.suspendido() || ajustes.comunidadPreguntada()) {
            return;
        }
        notificaciones.agregarUnaVez("comunidad", "¿Nos ayudas a contar? Suma tu instalación de Códice (+1 anónimo) ♥",
                () -> preguntarInstalacion(web));
    }

    private void preguntarInstalacion(String web) {
        JTextField codigo = new JTextField(14);
        codigo.putClientProperty("JTextField.placeholderText", "Opcional");
        JPanel panel = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        panel.add(new JLabel("<html><body style='width:340px'>Códice no envía nada sin tu permiso. Si aceptas, "
                + "se suma <b>+1</b> al contador de instalaciones de la web, sin tu nombre ni datos de tu equipo."
                + "</body></html>"));
        panel.add(new JLabel("¿Te invitó alguien? Escribe su código y le das un crédito:"));
        panel.add(codigo);
        Object[] opciones = {"Sí, contar mi instalación", "No, gracias"};
        int r = JOptionPane.showOptionDialog(frame, panel, "Comunidad de Códice", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
        if (r == JOptionPane.CLOSED_OPTION) {
            return;
        }
        ajustes.comunidadPreguntada(true);
        if (r != 0) {
            return;
        }
        String escrito = codigo.getText();
        if (!escrito.isBlank() && codice.comunidad.Comunidad.normalizarCodigo(escrito) == null) {
            avisar("Ese código no parece válido; igual contamos tu instalación.");
        }
        new Thread(() -> {
            boolean ok = codice.comunidad.Comunidad.contarInstalacion(web, escrito);
            javax.swing.SwingUtilities.invokeLater(() -> avisar(ok ? "¡Gracias por sumarte a la comunidad! ♥"
                    : "No se pudo contar ahora (sin conexión). No pasa nada."));
        }, "codice-comunidad").start();
    }

    private void mostrarGit() {
        if (!gitVisible()) {
            mostrarLado("github");
        }
        panelGit.refrescar();
    }

    private boolean ladoAbierto() {
        return division.getDividerLocation() > 8;
    }

    private boolean gitVisible() {
        return "github".equals(ladoActual) && ladoAbierto();
    }

    /** Como en VS Code: un clic abre ese panel; otro clic en el mismo lo cierra. */
    private void mostrarLado(String id) {
        if (id.equals(ladoActual) && ladoAbierto()) {
            alternarBarra();
            return;
        }
        ladoActual = id;
        cartasLado.show(lateral, id);
        if (!ladoAbierto()) {
            alternarBarra();
        }
        actividad.activo(id);
        if ("github".equals(id)) {
            panelGit.refrescar();
        }
    }

    @Override
    public void mostrarTexto(String nombre, String texto) {
        abrirTextoNuevo(nombre, texto);
    }

    private void mostrarAtajos() {
        DialogoAtajos.mostrar(frame, teclado, ordenes, () -> {
            try {
                teclado.guardar();
            } catch (IOException e) {
                error("No se pudieron guardar los atajos.", e);
            }
            aplicarAtajos();
        });
    }

    /** Corre un comando propio en la consola, en la carpeta del proyecto. {archivo} es el archivo abierto. */
    private void correrPropio(Teclado.Propio propio) {
        Documento documento = activo();
        if (carpeta != null) {
            consola.fijarDirectorio(carpeta);
        } else if (documento != null && documento.ruta != null && documento.ruta.getParent() != null) {
            consola.fijarDirectorio(documento.ruta.getParent());
        }
        String linea = propio.comando();
        if (linea.contains("{archivo}")) {
            if (documento == null || documento.ruta == null) {
                consola.nota("«" + propio.nombre() + "» usa {archivo}: abre o guarda un archivo primero.");
                frame.revalidate();
                return;
            }
            linea = linea.replace("{archivo}", Ejecutable.citar(documento.ruta, Atajos.windows()));
        }
        consola.ejecutar(linea);
        frame.revalidate();
    }

    @Override
    public void documentoEditado(Documento documento) {
        tiempo.latido();
        int indice = documentos.indexOf(documento);
        if (indice >= 0) {
            pestanas.setTitleAt(indice, documento.tituloPestaña());
            if (documento.ruta != null) {
                pestanas.setToolTipTextAt(indice, documento.ruta.toString());
            }
        }
        if (documento == activo()) {
            actualizarTitulo(documento);
            estado.mostrar(documento, carpeta);
        }
    }

    @Override
    public void cursorMovido(Documento documento) {
        tiempo.latido();
        if (documento == activo()) {
            estado.mostrar(documento, carpeta);
        }
    }

    public void nuevoArchivo() {
        Documento documento = crearDocumento();
        documento.alias = aliasNuevo();
        documento.cargar("", "\n", "UTF-8", Lenguaje.TEXTO, null);
        agregar(documento);
        documento.area.requestFocusInWindow();
    }

    void abrirTextoNuevo(String nombreArchivo, String texto) {
        Documento documento = crearDocumento();
        documento.alias = nombreArchivo == null || nombreArchivo.isBlank() ? aliasNuevo() : nombreArchivo;
        documento.cargar(texto == null ? "" : texto, "\n", "UTF-8",
                Lenguaje.porNombre(documento.alias), null);
        agregar(documento);
        documento.area.requestFocusInWindow();
    }

    private void abrirPlantilla(Gestor.PlantillaLista plantilla) {
        try {
            abrirTextoNuevo(plantilla.nombreArchivo(), Files.readString(plantilla.archivo()));
        } catch (IOException e) {
            error("No se pudo abrir la plantilla.", e);
        }
    }

    public void mostrarComplementos() {
        DialogoComplementos.mostrar(frame, complementos, new DialogoComplementos.Anfitrion() {
            @Override
            public void abrirProyecto(Path carpetaProyecto) {
                abrirCarpeta(carpetaProyecto);
            }

            @Override
            public void nuevoDesdePlantilla(String nombreArchivo, String texto) {
                abrirTextoNuevo(nombreArchivo, texto);
            }

            @Override
            public void abrirRadar() {
                SwingUtilities.invokeLater(Ventana.this::mostrarRadar);
            }
        });
    }

    private void mostrarApoyo() {
        DialogoApoyo.mostrar(frame, apoyo);
    }

    /** Un solo aviso, en la campanita y sin ventana, cuando alguien ya lleva muchas horas con Códice. */
    private void revisarApoyo() {
        if (!apoyo.hayAlgo() || ajustes.suspendido() || ajustes.apoyoAvisado()) {
            return;
        }
        if (tiempo.totalGeneral().compareTo(java.time.Duration.ofHours(20)) >= 0) {
            ajustes.apoyoAvisado(true);
            notificaciones.agregar("Llevas más de 20 horas trabajando con Códice. Si te sirve, puedes apoyarlo ♥",
                    this::mostrarApoyo);
        }
    }

    private void mostrarCronometro() {
        VentanaCronometro.mostrar(frame, cronometro, () -> actividad.insignia("cronometro", cronometro.corriendo()));
    }

    private Cuaderno cuaderno() {
        if (cuaderno == null) {
            cuaderno = ajustes.suspendido() ? Cuaderno.enMemoria() : Cuaderno.deUsuario();
        }
        return cuaderno;
    }

    private void mostrarCuaderno() {
        VentanaCuaderno.mostrar(frame, cuaderno());
    }

    /** Lo seleccionado en el editor pasa a una nota nueva, con el archivo y la línea de donde salió. */
    private void seleccionANotas() {
        Documento documento = activo();
        String seleccion = documento == null ? null : documento.area.getSelectedText();
        if (seleccion == null || seleccion.isBlank()) {
            mostrarCuaderno();
            return;
        }
        String origen = documento.nombreVisible() + ":" + (documento.area.getCaretLineNumber() + 1);
        String texto = "```" + documento.lenguaje.name().toLowerCase(java.util.Locale.ROOT) + "\n" + seleccion.strip()
                + "\n```\n\nDe " + origen + "\n";
        VentanaCuaderno.mostrarConNota(frame, cuaderno(), "Fragmento de " + documento.nombreVisible(), texto, "codigo");
    }

    private void mostrarDesafios() {
        if (progresoDesafios == null) {
            progresoDesafios = ajustes.suspendido() ? new Progreso(null) : Progreso.deUsuario();
        }
        VentanaDesafios.mostrar(frame, new VentanaDesafios.Anfitrion() {
            @Override
            public void abrir(Path archivo) {
                abrirArchivo(archivo);
                frame.toFront();
            }

            @Override
            public void guardarSiEstaAbierto(Path archivo) {
                for (Documento d : documentos) {
                    if (archivo.equals(d.ruta) && d.sucio) {
                        guardar(d);
                    }
                }
            }
        }, progresoDesafios);
    }

    private void aplicarTema(codice.tema.Paleta nueva) {
        ajustes.tema(nueva.id());
        TemaInterfaz.aplicar(nueva);
        frame.setJMenuBar(menu());
    }

    private void fijarTipografia(String nueva) {
        TemaInterfaz.tipografia(nueva);
        ajustes.tipografia(nueva);
        for (Documento documento : documentos) {
            documento.aplicarFuente(ajustes.fuente());
        }
    }

    private void mostrarAjustes() {
        VentanaAjustes.mostrar(frame, ajustesAnfitrion());
    }

    private VentanaAjustes.Anfitrion ajustesAnfitrion() {
        return new VentanaAjustes.Anfitrion() {
            @Override
            public String tema() {
                return codice.tema.Paleta.actual().id();
            }

            @Override
            public void tema(String id) {
                aplicarTema(codice.tema.Paleta.porId(id));
                SwingUtilities.invokeLater(() -> VentanaAjustes.refrescar(frame, this));
            }

            @Override
            public String tipografia() {
                return TemaInterfaz.tipografia();
            }

            @Override
            public void tipografia(String cual) {
                fijarTipografia(cual);
            }

            @Override
            public int fuente() {
                return ajustes.fuente();
            }

            @Override
            public void fuente(int puntos) {
                cambiarFuente(puntos - ajustes.fuente());
            }

            @Override
            public String estiloBarra() {
                return ajustes.estiloBarra();
            }

            @Override
            public void estiloBarra(String estilo) {
                ajustes.estiloBarra(estilo);
                actividad.estilo(BarraActividad.Estilo.valueOf(estilo.toUpperCase(java.util.Locale.ROOT)));
            }

            @Override
            public boolean franja() {
                return franja.isVisible();
            }

            @Override
            public void franja(boolean visible) {
                if (visible != franja.isVisible()) {
                    alternarFranja();
                }
            }

            @Override
            public boolean mapa() {
                return ajustes.mapa();
            }

            @Override
            public void mapa(boolean visible) {
                if (visible != ajustes.mapa()) {
                    alternarMapa();
                }
            }

            @Override
            public boolean autocompletar() {
                return ajustes.autocompletar();
            }

            @Override
            public void autocompletar(boolean activo) {
                ajustes.autocompletar(activo);
                documentos.forEach(Documento::ocultarSugerencias);
                frame.setJMenuBar(menu());
            }

            @Override
            public boolean modoIa() {
                return "ia".equals(ajustes.modoSugerencia());
            }

            @Override
            public void modoIa(boolean ia) {
                ajustes.modoSugerencia(ia ? "ia" : "codice");
                frame.setJMenuBar(menu());
                if (ia && ajustes.claveIa().isBlank() && Completar.claveDisponible().isBlank()) {
                    pedirClave();
                }
            }

            @Override
            public boolean aprender() {
                return ajustes.aprender();
            }

            @Override
            public void aprender(boolean activo) {
                ajustes.aprender(activo);
                if (activo) {
                    MotorLocal.unico().encender();
                }
                frame.setJMenuBar(menu());
            }

            @Override
            public void pedirClaveIa() {
                pedirClave();
            }

            @Override
            public void abrirAtajos() {
                mostrarAtajos();
            }

            @Override
            public void abrirTiempo() {
                mostrarTiempo(0);
            }

            @Override
            public void abrirApoyo() {
                mostrarApoyo();
            }

            @Override
            public boolean hayApoyo() {
                return apoyo.hayAlgo();
            }
        };
    }

    private void mostrarTiempo(int pestana) {
        VentanaTiempo.mostrar(frame, tiempo, pestana);
    }

    private void alternarFranja() {
        boolean visible = !franja.isVisible();
        franja.setVisible(visible);
        ajustes.franja(visible);
        frame.revalidate();
    }

    /** El Radar es un complemento: si falta, se ofrece instalarlo en el momento. */
    public void mostrarRadar() {
        if (carpeta == null) {
            JOptionPane.showMessageDialog(frame, "Abre una carpeta para analizar su proyecto.", "Radar de calidad",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (!complementos.estaInstalado("radar")) {
            int respuesta = JOptionPane.showConfirmDialog(frame,
                    "El Radar de calidad es un complemento de Códice y aún no está instalado.\n"
                            + "Revisa secretos, pendientes, errores tragados y funciones enormes.\n\n¿Instalarlo ahora?",
                    "Radar de calidad", JOptionPane.YES_NO_OPTION);
            if (respuesta != JOptionPane.YES_OPTION) {
                return;
            }
            try {
                complementos.instalarIncluido("radar");
            } catch (IOException e) {
                error("No se pudo instalar el complemento.", e);
                return;
            }
        }
        VentanaRadar.mostrar(frame, new VentanaRadar.Anfitrion() {
            @Override
            public Path carpeta() {
                return carpeta;
            }

            @Override
            public List<Path> archivos() {
                return archivos.isEmpty() ? IndiceProyecto.listar(carpeta) : archivos;
            }

            @Override
            public void abrirEn(Path ruta, int linea) {
                Ventana.this.abrirEn(ruta, linea);
            }

            @Override
            public String modo() {
                return ajustes.radarModo();
            }

            @Override
            public void modo(String modo) {
                ajustes.radarModo(modo);
            }
        });
    }

    private codice.guias.Avance avanceGuias;

    private void mostrarGuias() {
        mostrarGuias(null);
    }

    private void mostrarGuias(String guiaId) {
        if (avanceGuias == null) {
            avanceGuias = ajustes.suspendido() ? codice.guias.Avance.enMemoria() : codice.guias.Avance.deUsuario();
        }
        VentanaGuias.mostrar(frame, new VentanaGuias.Anfitrion() {
            @Override
            public Path carpeta() {
                return carpeta;
            }

            @Override
            public void ejecutar(String comando) {
                consola.fijarDirectorio(carpeta);
                consola.ejecutar(comando);
                frame.revalidate();
            }

            @Override
            public void abrir(Path archivo) {
                abrirArchivo(archivo);
                if (carpeta != null && archivo.startsWith(carpeta)) {
                    barra.refrescar();
                }
            }
        }, avanceGuias, guiaId);
    }

    /** El catálogo de lenguajes: crea el proyecto con su primer programa, lo abre y dice cómo correrlo. */
    private void elegirLenguajeInicio() {
        DialogoLenguajes.Eleccion e = DialogoLenguajes.elegir(frame);
        if (e == null) {
            return;
        }
        try {
            NuevoProyecto.Creado creado = NuevoProyecto.crearDesde(e.padre(), e.nombre(), e.inicio());
            abrirCarpeta(creado.carpeta());
            if (creado.principal() != null) {
                abrirArchivo(creado.principal());
            }
            avisar("¡Listo! Para ejecutarlo: " + e.inicio().ejecutar());
        } catch (IOException ex) {
            error("No se pudo crear el proyecto.", ex);
        }
    }

    /** Pide la dirección del repositorio y dónde dejarlo; clona en segundo plano y abre la carpeta. */
    private void clonarProyecto() {
        Path[] padre = {NuevoProyecto.carpetaPorDefecto()};
        JTextField direccion = new JTextField(32);
        direccion.putClientProperty("JTextField.placeholderText", "usuario/repo o https://github.com/usuario/repo");
        JLabel donde = new JLabel(padre[0].toString());
        donde.setForeground(TemaInterfaz.TENUE);
        JButton elegir = new JButton("Elegir…");
        elegir.addActionListener(e -> {
            Path p = Selectores.carpeta(frame, padre[0]);
            if (p != null) {
                padre[0] = p;
                donde.setText(p.toString());
            }
        });
        JPanel lugar = new JPanel(new BorderLayout(8, 0));
        lugar.add(donde, BorderLayout.CENTER);
        lugar.add(elegir, BorderLayout.EAST);
        JLabel nota = new JLabel("<html><small>Sirve con GitHub, GitLab, Bitbucket o cualquier servidor git. "
                + "Los repos privados de GitHub usan tu sesión de GitHub en Códice.</small></html>");
        nota.setForeground(TemaInterfaz.TENUE);
        JPanel panel = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        panel.add(new JLabel("Dirección del repositorio"));
        panel.add(direccion);
        panel.add(new JLabel("Se crea dentro de"));
        panel.add(lugar);
        panel.add(nota);
        javax.swing.SwingUtilities.invokeLater(direccion::requestFocusInWindow);
        if (JOptionPane.showConfirmDialog(frame, panel, "Clonar proyecto", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String url = codice.git.Clonacion.normalizar(direccion.getText());
        if (url == null) {
            JOptionPane.showMessageDialog(frame, "No reconozco esa dirección. Prueba con «usuario/repo» o con la URL "
                    + "que da el botón «Code» de GitHub.", "Clonar proyecto", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Path destino = padre[0].resolve(codice.git.Clonacion.carpeta(url));
        estado.aviso("Clonando " + url + "…", null);
        new javax.swing.SwingWorker<codice.git.Git.Salida, Void>() {
            @Override
            protected codice.git.Git.Salida doInBackground() throws IOException {
                Files.createDirectories(padre[0]);
                return new codice.git.Git(padre[0]).clonar(url, destino);
            }

            @Override
            protected void done() {
                try {
                    codice.git.Git.Salida s = get();
                    if (s.ok() && Files.isDirectory(destino)) {
                        avisar("Clonado en " + destino);
                        abrirCarpeta(destino);
                    } else {
                        avisar("No se pudo clonar");
                        JOptionPane.showMessageDialog(frame, PanelGit.traducir(s.motivo()), "Clonar proyecto",
                                JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception e) {
                    error("No se pudo clonar el proyecto.", e);
                }
            }
        }.execute();
    }

    private void mostrarArquitectura() {
        if (carpeta == null) {
            JOptionPane.showMessageDialog(frame, "Abre una carpeta para ver la arquitectura de su proyecto.",
                    "Arquitectura", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        VentanaArquitectura.mostrar(frame, new VentanaArquitectura.Anfitrion() {
            @Override
            public Path carpeta() {
                return carpeta;
            }

            @Override
            public List<Path> archivos() {
                return archivos.isEmpty() ? IndiceProyecto.listar(carpeta) : archivos;
            }

            @Override
            public void abrirEn(Path ruta, int linea) {
                Ventana.this.abrirEn(ruta, linea);
            }
        });
    }

    public void abrirCarpeta(Path ruta) {
        if (ruta == null || !Files.isDirectory(ruta)) {
            return;
        }
        carpeta = ruta.toAbsolutePath().normalize();
        ajustes.carpeta(carpeta);
        tiempo.proyecto(carpeta);
        barra.fijar(carpeta);
        panelGit.refrescar();
        if (!ajustes.suspendido()) {
            pizarra.usar(carpeta);
        }
        consola.fijarDirectorio(carpeta);
        reindexar();
        sugerirCarpeta(carpeta);
    }

    public void abrirArchivo(Path ruta) {
        abrirArchivo(ruta, null);
    }

    /** Por encima de esto no se abre: el editor guardaría varias copias del texto en memoria. */
    private static final long LIMITE_ABRIR = 100_000_000L;
    /** Hasta aquí se lee en el momento; más grande se lee en segundo plano para no congelar la ventana. */
    private static final long LECTURA_INMEDIATA = 1_000_000L;

    private void abrirArchivo(Path ruta, Runnable despues) {
        if (ruta == null) {
            return;
        }
        Path absoluta = ruta.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absoluta)) {
            return;
        }
        for (int i = 0; i < documentos.size(); i++) {
            if (absoluta.equals(documentos.get(i).ruta)) {
                pestanas.setSelectedIndex(i);
                if (despues != null) {
                    despues.run();
                }
                return;
            }
        }
        if (abriendo.contains(absoluta)) {
            return;
        }
        long peso;
        try {
            peso = Files.size(absoluta);
        } catch (IOException e) {
            error("No se pudo abrir el archivo.", e);
            return;
        }
        if (peso > LIMITE_ABRIR) {
            JOptionPane.showMessageDialog(frame,
                    "Ese archivo pesa " + peso / 1_000_000 + " MB y es demasiado grande para editarlo aquí.\n"
                            + "Para mirar un registro enorme es mejor un visor como less o tail.",
                    "Códice", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (peso > 5_000_000) {
            int respuesta = JOptionPane.showConfirmDialog(frame,
                    "El archivo pesa " + peso / 1_000_000 + " MB. Se abrirá en modo recortado\n"
                            + "(sin plegado, mapa ni marcas) para que siga fluido. ¿Abrirlo?",
                    "Códice", JOptionPane.OK_CANCEL_OPTION);
            if (respuesta != JOptionPane.OK_OPTION) {
                return;
            }
        }
        if (peso <= LECTURA_INMEDIATA) {
            try {
                mostrarLeido(absoluta, TextoArchivo.leer(Files.readAllBytes(absoluta)), despues);
            } catch (IOException e) {
                error("No se pudo abrir el archivo.", e);
            }
            return;
        }
        abriendo.add(absoluta);
        frame.getRootPane().setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        avisar("Abriendo " + absoluta.getFileName() + "…");
        new SwingWorker<TextoArchivo, Void>() {
            @Override
            protected TextoArchivo doInBackground() throws IOException {
                try {
                    return TextoArchivo.leer(Files.readAllBytes(absoluta));
                } catch (OutOfMemoryError e) {
                    throw new IOException("No hay memoria suficiente para abrir este archivo.");
                }
            }

            @Override
            protected void done() {
                abriendo.remove(absoluta);
                frame.getRootPane().setCursor(java.awt.Cursor.getDefaultCursor());
                try {
                    mostrarLeido(absoluta, get(), despues);
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable causa = e.getCause();
                    error("No se pudo abrir el archivo.", causa instanceof Exception x ? x : e);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void mostrarLeido(Path absoluta, TextoArchivo leido, Runnable despues) {
        if (leido.binario) {
            JOptionPane.showMessageDialog(frame, "Ese archivo no es de texto.", "Códice",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Documento documento = crearDocumento();
        documento.cargar(leido.texto, leido.finLinea, leido.codificacion,
                Lenguaje.porNombre(absoluta.getFileName().toString()), absoluta);
        agregar(documento);
        ensenar(documento);
        if (documento.modoRecortado()) {
            avisar("Archivo grande: " + documento.nivel.etiqueta + " (sin plegado ni mapa)");
        }
        if (despues != null) {
            despues.run();
        }
    }

    private Documento crearDocumento() {
        Documento documento = new Documento(this, ajustes);
        documento.mapaVisible(ajustes.mapa());
        documento.aplicarFuente(ajustes.fuente());
        documento.instalarAtajos(teclasDelEditor());
        return documento;
    }

    private void agregar(Documento documento) {
        documentos.add(documento);
        pestanas.addTab(documento.tituloPestaña(), documento.panel);
        int indice = documentos.size() - 1;
        if (documento.ruta != null) {
            pestanas.setToolTipTextAt(indice, documento.ruta.toString());
        }
        pestanas.setSelectedIndex(indice);
        cartas.show(pila, "editor");
        if (documento.ruta != null) {
            barra.mostrar(documento.ruta);
        }
        alCambiarPestaña();
    }

    private void pedirArchivo() {
        Path ruta = Selectores.archivo(frame, carpeta, false, null);
        if (ruta != null) {
            if (carpeta == null && ruta.getParent() != null) {
                abrirCarpeta(ruta.getParent());
            }
            abrirArchivo(ruta);
        }
    }

    private void guardarActivo() {
        guardar(activo());
    }

    private void guardarActivoComo() {
        guardarComo(activo());
    }

    private boolean guardar(Documento documento) {
        if (documento == null) {
            return false;
        }
        if (documento.ruta == null) {
            return guardarComo(documento);
        }
        try {
            if (documento.ruta.getParent() != null) {
                Files.createDirectories(documento.ruta.getParent());
            }
            String texto = documento.area.getText();
            ArchivoSeguro.escribir(documento.ruta, TextoArchivo.escribir(texto, documento.finLinea, documento.codificacion));
            documento.marcarLimpio();
            if (!documento.modoRecortado()) {
                simbolos.actualizar(documento.ruta, documento.lenguaje, texto);
                ensenar(documento, texto);
            }
            if (gitVisible()) {
                panelGit.refrescar();
            }
            return true;
        } catch (IOException e) {
            error("No se pudo guardar.", e);
            return false;
        }
    }

    /** Pasa el archivo al motor local. Los .env y el texto suelto no se aprenden. */
    private void ensenar(Documento documento) {
        if (!documento.modoRecortado()) {
            ensenar(documento, null);
        }
    }

    private void ensenar(Documento documento, String texto) {
        if (!ajustes.aprender() || documento.ruta == null
                || documento.lenguaje == Lenguaje.ENTORNO || documento.lenguaje == Lenguaje.TEXTO) {
            return;
        }
        MotorLocal.unico().aprender(documento.lenguaje.nombre, documento.ruta,
                texto == null ? documento.area.getText() : texto);
    }

    private void mostrarAprendido() {
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return MotorLocal.unico().estado();
            }

            @Override
            protected void done() {
                String texto;
                try {
                    texto = get();
                } catch (Exception e) {
                    texto = "El motor no contestó.";
                }
                JTextArea area = new JTextArea(texto);
                area.setEditable(false);
                area.setOpaque(false);
                area.setFont(TemaInterfaz.fuenteMono(12));
                Object[] botones = {"Cerrar", "Olvidar todo"};
                int eleccion = JOptionPane.showOptionDialog(frame, area, "Lo que aprendió Códice",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, botones, botones[0]);
                if (eleccion == 1 && JOptionPane.showConfirmDialog(frame,
                        "Se borra todo lo aprendido en este equipo. ¿Seguir?", "Códice",
                        JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                    olvidarAprendido();
                }
            }
        }.execute();
    }

    private void olvidarAprendido() {
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return MotorLocal.unico().olvidar();
            }

            @Override
            protected void done() {
                boolean ok;
                try {
                    ok = get();
                } catch (Exception e) {
                    ok = false;
                }
                JOptionPane.showMessageDialog(frame, ok ? "Listo. Empieza de cero." : "No pude borrar lo aprendido.",
                        "Códice", JOptionPane.INFORMATION_MESSAGE);
            }
        }.execute();
    }

    private boolean guardarComo(Documento documento) {
        if (documento == null) {
            return false;
        }
        Selectores.Formato formato = Selectores.formato(frame, documento.lenguaje, documento.finLinea);
        if (formato == null) {
            return false;
        }
        String sugerido = NombreArchivo.sugerido(documento.nombreVisible(), formato.lenguaje());
        Path elegido = Selectores.archivo(frame, carpeta, true, sugerido);
        if (elegido == null) {
            return false;
        }
        Path destino = elegido.getFileName() == null ? elegido
                : elegido.resolveSibling(NombreArchivo.completar(elegido.getFileName().toString(), formato.lenguaje()));
        documento.finLinea = formato.finLinea();
        documento.ruta = destino;
        documento.fijarLenguaje(Lenguaje.porNombre(destino.getFileName().toString()));
        boolean guardado = guardar(documento);
        if (guardado) {
            if (carpeta == null && destino.getParent() != null) {
                abrirCarpeta(destino.getParent());
            } else {
                barra.refrescar();
                reindexar();
            }
            barra.mostrar(destino);
            documentoEditado(documento);
        }
        return guardado;
    }

    private void cerrarActiva() {
        cerrarIndice(pestanas.getSelectedIndex());
    }

    private void cerrarIndice(int indice) {
        if (indice < 0 || indice >= documentos.size()) {
            return;
        }
        Documento documento = documentos.get(indice);
        if (!confirmar(documento)) {
            return;
        }
        documento.cerrar();
        documentos.remove(indice);
        pestanas.remove(indice);
        if (documentos.isEmpty()) {
            cartas.show(pila, "bienvenida");
            actualizarTitulo(null);
            estado.mostrar(null, carpeta);
        }
    }

    private boolean confirmar(Documento documento) {
        if (documento == null || !documento.sucio) {
            return true;
        }
        Object[] opciones = {"Guardar", "No guardar", "Cancelar"};
        int respuesta = JOptionPane.showOptionDialog(frame,
                "¿Guardar los cambios de " + documento.nombreVisible() + "?",
                "Códice", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, opciones, opciones[0]);
        if (respuesta == 0) {
            return guardar(documento);
        }
        return respuesta == 1;
    }

    private void fijarLenguaje(Lenguaje lenguaje) {
        Documento documento = activo();
        if (documento == null || lenguaje == null) {
            return;
        }
        documento.fijarLenguaje(lenguaje);
        estado.mostrar(documento, carpeta);
    }

    private void ciclarEspacios() {
        Documento documento = activo();
        if (documento != null) {
            documento.ciclarEspacios();
        }
    }

    private void ciclarFin() {
        Documento documento = activo();
        if (documento != null) {
            documento.ciclarFin();
        }
    }

    private void alternarBarra() {
        if (division.getDividerLocation() <= 8) {
            division.setDividerLocation(anchoBarra);
            ajustes.barra(true);
        } else {
            anchoBarra = Math.max(180, division.getDividerLocation());
            division.setDividerLocation(0);
            ajustes.barra(false);
        }
        actividad.activo(ladoAbierto() ? ladoActual : "");
    }

    private void alternarMapa() {
        boolean visible = !ajustes.mapa();
        ajustes.mapa(visible);
        for (Documento documento : documentos) {
            documento.mapaVisible(visible);
        }
    }

    private void alternarConsola() {
        if (consola.isVisible()) {
            consola.setVisible(false);
            Documento documento = activo();
            if (documento != null) {
                documento.area.requestFocusInWindow();
            }
        } else {
            consola.mostrar();
        }
        frame.revalidate();
    }

    /** Alterna la letra del editor entre Códice Mono y Códice Script y la aplica a todo lo abierto. */
    private void alternarTipografia() {
        String nueva = "script".equals(TemaInterfaz.tipografia()) ? "mono" : "script";
        TemaInterfaz.tipografia(nueva);
        ajustes.tipografia(nueva);
        for (Documento documento : documentos) {
            documento.aplicarFuente(ajustes.fuente());
        }
        avisar("Tipografía: " + ("script".equals(nueva) ? "Códice Script" : "Códice Mono"));
    }

    private void cambiarFuente(int delta) {
        int puntos = Math.max(10, Math.min(32, ajustes.fuente() + delta));
        ajustes.fuente(puntos);
        for (Documento documento : documentos) {
            documento.aplicarFuente(puntos);
        }
    }

    /**
     * Nuevo proyecto: nombre, dónde y de qué tipo. Vacío es solo la carpeta.
     * Puede dejarlo como repositorio git con el primer commit hecho.
     */
    private void nuevoProyecto(boolean vacio) {
        Path[] padre = {NuevoProyecto.carpetaPorDefecto()};
        JTextField nombre = new JTextField(NuevoProyecto.nombreLibre(padre[0], vacio ? "proyecto" : "mi-proyecto"), 22);
        JLabel donde = new JLabel(padre[0].toString());
        JButton elegir = new JButton("Elegir…");
        elegir.addActionListener(e -> {
            Path p = Selectores.carpeta(frame, carpeta);
            if (p != null) {
                padre[0] = p;
                donde.setText(p.toString());
            }
        });
        javax.swing.JComboBox<Oficio> tipo = new javax.swing.JComboBox<>(Oficio.values());
        tipo.setRenderer((lista, valor, i, sel, foco) -> new JLabel(valor == null ? "" : valor.nombre + " — " + valor.detalle));
        Oficio sugerido = Oficio.porId(ajustes.oficio());
        if (sugerido != null) {
            tipo.setSelectedItem(sugerido);
        }
        javax.swing.JCheckBox git = new javax.swing.JCheckBox("Crear repositorio git con el primer commit", !vacio);

        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.insets = new java.awt.Insets(4, 4, 4, 4);
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.fill = java.awt.GridBagConstraints.HORIZONTAL;
        c.gridy = 0;
        panel.add(new JLabel("Nombre"), c);
        panel.add(nombre, c);
        c.gridy = 1;
        panel.add(new JLabel("Dónde"), c);
        JPanel dondeFila = new JPanel(new BorderLayout(8, 0));
        dondeFila.add(donde, BorderLayout.CENTER);
        dondeFila.add(elegir, BorderLayout.EAST);
        panel.add(dondeFila, c);
        if (!vacio) {
            c.gridy = 2;
            panel.add(new JLabel("Tipo"), c);
            panel.add(tipo, c);
        }
        c.gridy = 3;
        c.gridx = 1;
        panel.add(git, c);

        String titulo = vacio ? "Nuevo proyecto vacío" : "Nuevo proyecto";
        while (true) {
            int r = JOptionPane.showConfirmDialog(frame, panel, titulo, JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (r != JOptionPane.OK_OPTION) {
                return;
            }
            String problema = NuevoProyecto.problema(padre[0], nombre.getText());
            if (problema == null) {
                break;
            }
            JOptionPane.showMessageDialog(frame, problema, titulo, JOptionPane.WARNING_MESSAGE);
        }
        try {
            NuevoProyecto.Creado creado = NuevoProyecto.crear(padre[0], nombre.getText(),
                    vacio ? null : (Oficio) tipo.getSelectedItem());
            if (git.isSelected()) {
                codice.git.Git g = new codice.git.Git(creado.carpeta());
                g.iniciar();
                if (creado.principal() != null) {
                    g.git("add", "-A");
                    g.git("commit", "-q", "-m", "Primer commit");
                }
            }
            if (!vacio) {
                ajustes.oficio(((Oficio) tipo.getSelectedItem()).id);
            }
            abrirCarpeta(creado.carpeta());
            if (creado.principal() != null) {
                abrirArchivo(creado.principal());
            }
        } catch (IOException e) {
            error("No se pudo crear el proyecto.", e);
        }
    }

    private void mostrarPizarra() {
        if (carpeta == null) {
            JOptionPane.showMessageDialog(frame, "Abre la carpeta del proyecto para usar su pizarra.",
                    "Pizarra", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (ajustes.suspendido()) {
            return;
        }
        pizarra.usar(carpeta);
        VentanaPizarra.mostrar(frame, pizarra, carpeta.getFileName() == null ? "proyecto"
                : carpeta.getFileName().toString());
    }

    private void alternarEquipo() {
        boolean visible = !equipo.isVisible();
        equipo.setVisible(visible);
        ajustes.equipo(visible);
        if (visible) {
            equipo.mostrar("mensajes");
        }
        frame.revalidate();
    }

    /** Abre el panel del equipo en «mensajes» o «avisos». */
    private void mostrarEquipo(String cual) {
        if (!equipo.isVisible()) {
            equipo.setVisible(true);
            ajustes.equipo(true);
            frame.revalidate();
        }
        equipo.mostrar(cual);
    }

    private void alternarTablero() {
        boolean visible = !tablero.isVisible();
        tablero.setVisible(visible);
        ajustes.tablero(visible);
        frame.revalidate();
    }

    /** Pasa al tema anterior o siguiente de la lista, como la palanca del tablero. */
    private void cambiarTema(int paso) {
        List<codice.tema.Paleta> todas = codice.tema.Paleta.TODAS;
        int i = todas.indexOf(codice.tema.Paleta.actual());
        codice.tema.Paleta nueva = todas.get(Math.floorMod(i + paso, todas.size()));
        // El menú se rehace dentro para que el tema marcado sea el nuevo.
        aplicarTema(nueva);
    }

    private void elegirOficio() {
        Oficio oficio = DialogoOficio.elegir(frame);
        if (oficio != null) {
            ajustes.oficio(oficio.id);
            aplicarOficio(oficio);
        }
    }

    private void aplicarOficio(Oficio oficio) {
        Documento documento = activo();
        boolean vacio = documento == null || documento.area.getText().isBlank();
        if (documento != null && !vacio) {
            int respuesta = JOptionPane.showConfirmDialog(frame,
                    "Hay texto en esta pestaña. ¿Abro un archivo nuevo de " + oficio.nombre + "?",
                    "Códice", JOptionPane.YES_NO_OPTION);
            if (respuesta != JOptionPane.YES_OPTION) {
                documento.fijarLenguaje(oficio.lenguaje);
                estado.mostrar(documento, carpeta);
                return;
            }
        } else if (documento != null) {
            documento.alias = oficio.alias;
            documento.cargar(oficio.plantilla(), "\n", "UTF-8", oficio.lenguaje, null);
            pestanas.setTitleAt(documentos.indexOf(documento), documento.tituloPestaña());
            estado.mostrar(documento, carpeta);
            documento.area.requestFocusInWindow();
            return;
        }
        Documento nuevo = crearDocumento();
        nuevo.alias = oficio.alias;
        nuevo.cargar(oficio.plantilla(), "\n", "UTF-8", oficio.lenguaje, null);
        agregar(nuevo);
    }

    private void sugerirCarpeta(Path raiz) {
        new SwingWorker<Oficio, Void>() {
            @Override
            protected Oficio doInBackground() {
                return Detector.mirar(raiz);
            }

            @Override
            protected void done() {
                if (isCancelled() || raiz == null || !raiz.equals(carpeta)) {
                    return;
                }
                Oficio oficio;
                try {
                    oficio = get();
                } catch (Exception e) {
                    return;
                }
                if (oficio == null || oficio.id.equals(ajustes.oficioDescartado(raiz))) {
                    aviso.ocultar();
                    return;
                }
                aviso.mostrar("Esto parece " + oficio.nombre + ". ¿Programamos así?", () -> {
                    ajustes.oficio(oficio.id);
                    ajustes.descartarOficio(raiz, oficio.id);
                    aviso.ocultar();
                    aplicarOficio(oficio);
                }, () -> {
                    ajustes.descartarOficio(raiz, oficio.id);
                    aviso.ocultar();
                });
            }
        }.execute();
    }

    private void alternarAutocompletado() {
        ajustes.autocompletar(!ajustes.autocompletar());
        documentos.forEach(Documento::ocultarSugerencias);
    }

    private void pedirClave() {
        JPasswordField campo = new JPasswordField(24);
        if (!ajustes.claveIa().isBlank()) {
            campo.setText(ajustes.claveIa());
        }
        JPanel panel = new JPanel(new java.awt.BorderLayout(0, 8));
        JLabel nota = new JLabel("<html><body style='width:340px'>Se guarda solo en este equipo. "
                + "En modo IA, el texto alrededor del cursor se envía a la API de xAI. "
                + "También vale la variable XAI_API_KEY.</body></html>");
        panel.add(nota, java.awt.BorderLayout.NORTH);
        panel.add(campo, java.awt.BorderLayout.CENTER);
        int respuesta = JOptionPane.showConfirmDialog(frame, panel, "Clave de la IA",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta == JOptionPane.OK_OPTION) {
            ajustes.claveIa(new String(campo.getPassword()));
        }
    }

    private void repintar() {
        SwingUtilities.updateComponentTreeUI(frame);
        pestanas.setBackground(TemaInterfaz.FONDO);
        pila.setBackground(TemaInterfaz.EDITOR);
        columna.setBackground(TemaInterfaz.EDITOR);
        division.setBackground(TemaInterfaz.LINEA);
        sur.setBackground(TemaInterfaz.FONDO);
        frame.getContentPane().setBackground(TemaInterfaz.FONDO);
        if (frame.getJMenuBar() != null) {
            frame.getJMenuBar().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, TemaInterfaz.LINEA));
        }
        bienvenida.repintar();
        franja.pintarColores();
        aviso.repintar();
        lateral.setBackground(TemaInterfaz.FONDO);
        actividad.repaint();
        panelGit.pintar();
        equipo.pintar();
        barra.repintar();
        estado.repintar();
        consola.repintar();
        busqueda.repintar();
        for (Documento documento : documentos) {
            documento.aplicarFuente(ajustes.fuente());
        }
        frame.repaint();
    }

    private void fuenteNormal() {
        ajustes.fuente(Ajustes.FUENTE_NORMAL);
        for (Documento documento : documentos) {
            documento.aplicarFuente(Ajustes.FUENTE_NORMAL);
        }
    }

    private void ejecutarArchivo() {
        Documento documento = activo();
        if (documento == null) {
            consola.nota("Abre un archivo para ejecutarlo, o escribe un comando en la consola.");
            return;
        }
        if ((documento.sucio || documento.ruta == null) && !guardar(documento)) {
            return;
        }
        String orden = Ejecutable.comando(documento.ruta, Atajos.windows());
        if (orden == null) {
            consola.nota("Este archivo no se ejecuta solo. Para Angular, React, Vue, Svelte, "
                    + "Tailwind o WordPress usa la consola, por ejemplo npm start o php -S localhost:8000.");
            return;
        }
        if (carpeta != null) {
            consola.fijarDirectorio(carpeta);
        } else if (documento.ruta.getParent() != null) {
            consola.fijarDirectorio(documento.ruta.getParent());
        }
        consola.ejecutar(orden);
    }

    private void salir() {
        if (cerrarSiPuede()) {
            tiempo.cerrar();
            System.exit(0);
        }
    }

    private void alCambiarPestaña() {
        Documento documento = activo();
        if (documento != null && documento.ruta != null) {
            barra.mostrar(documento.ruta);
        }
        actualizarTitulo(documento);
        estado.mostrar(documento, carpeta);
        busqueda.refrescar();
    }

    private void actualizarTitulo(Documento documento) {
        if (documento == null) {
            frame.setTitle("Códice");
            return;
        }
        frame.setTitle((documento.sucio ? "● " : "") + documento.nombreVisible() + " — Códice");
    }

    private void reindexar() {
        if (indexado != null) {
            indexado.cancel(true);
        }
        simbolos.vaciar();
        Path raiz = carpeta;
        indexado = new SwingWorker<>() {
            @Override
            protected List<Path> doInBackground() {
                return IndiceProyecto.listar(raiz);
            }

            @Override
            protected void done() {
                if (isCancelled() || raiz == null || !raiz.equals(carpeta)) {
                    return;
                }
                try {
                    archivos = get();
                    simbolos.reconstruir(archivos);
                } catch (Exception e) {
                    archivos = List.of();
                }
            }
        };
        indexado.execute();
    }

    private String aliasNuevo() {
        String alias = correlativo == 1 ? "sin título" : "sin título " + correlativo;
        correlativo++;
        for (Documento documento : documentos) {
            if (documento.ruta == null && alias.equals(documento.alias)) {
                return aliasNuevo();
            }
        }
        return alias;
    }

    private void instalarSoltar() {
        TransferHandler soltar = new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                try {
                    @SuppressWarnings("unchecked")
                    List<File> lista = (List<File>) support.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    for (File archivo : lista) {
                        abrirRuta(archivo.toPath());
                    }
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
        };
        frame.setTransferHandler(soltar);
        if (frame.getContentPane() instanceof JComponent contenido) {
            contenido.setTransferHandler(soltar);
        }
    }

    private JMenuBar menu() {
        JMenuBar barraMenu = new JMenuBar();
        barraMenu.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, TemaInterfaz.LINEA));

        JMenu archivo = new JMenu("Archivo");
        archivo.add(item("archivo.nuevo"));
        archivo.add(item("proyecto.lenguaje"));
        archivo.add(item("archivo.proyecto"));
        archivo.add(item("archivo.proyectoVacio"));
        archivo.add(item("archivo.abrir"));
        archivo.add(item("archivo.carpeta"));
        archivo.addSeparator();
        archivo.add(item("archivo.guardar"));
        archivo.add(item("archivo.guardarComo"));
        archivo.add(item("archivo.cerrar"));
        if (!Atajos.mac()) {
            archivo.addSeparator();
            archivo.add(item("archivo.salir"));
        }

        JMenu edicion = new JMenu("Edición");
        edicion.add(item("edicion.deshacer"));
        edicion.add(item("edicion.rehacer"));
        edicion.addSeparator();
        edicion.add(item("edicion.cortar"));
        edicion.add(item("edicion.copiar"));
        edicion.add(item("edicion.pegar"));
        edicion.add(item("edicion.todo"));
        edicion.addSeparator();
        edicion.add(item("edicion.comentar"));
        edicion.add(item("edicion.duplicar"));
        edicion.add(item("edicion.borrarLinea"));
        edicion.add(item("edicion.subir"));
        edicion.add(item("edicion.bajar"));
        edicion.add(item("edicion.sangrar"));
        edicion.add(item("edicion.desangrar"));
        edicion.addSeparator();
        edicion.add(item("edicion.siguiente"));
        edicion.add(item("edicion.todasIguales"));
        edicion.add(item("edicion.cursorArriba"));
        edicion.add(item("edicion.cursorAbajo"));
        edicion.add(item("edicion.cursoresLineas"));
        edicion.add(item("edicion.par"));
        edicion.addSeparator();
        edicion.add(item("edicion.plegar"));
        edicion.add(item("edicion.desplegar"));
        edicion.add(item("edicion.plegarTodo"));
        edicion.add(item("edicion.desplegarTodo"));
        edicion.add(item("edicion.plegarComentarios"));
        edicion.addSeparator();
        edicion.add(item("edicion.buscar"));
        edicion.add(item("edicion.linea"));
        edicion.add(item("edicion.archivo"));
        edicion.add(item("edicion.simbolo"));
        edicion.add(item("edicion.simboloProyecto"));
        edicion.add(item("edicion.definicion"));
        edicion.addSeparator();
        JCheckBoxMenuItem autocompletar = new JCheckBoxMenuItem("Autocompletado");
        autocompletar.setSelected(ajustes.autocompletar());
        autocompletar.addActionListener(e -> {
            ajustes.autocompletar(autocompletar.isSelected());
            documentos.forEach(Documento::ocultarSugerencias);
        });
        edicion.add(autocompletar);
        edicion.add(item("edicion.sugerir"));
        edicion.add(item("edicion.fragmentos"));
        edicion.add(item("edicion.emmet"));
        edicion.add(item("edicion.emmetEnvolver"));
        ButtonGroup modos = new ButtonGroup();
        JRadioButtonMenuItem modoCodice = new JRadioButtonMenuItem("Modo Códice");
        JRadioButtonMenuItem modoIa = new JRadioButtonMenuItem("Modo IA");
        modoCodice.setSelected(!"ia".equals(ajustes.modoSugerencia()));
        modoIa.setSelected("ia".equals(ajustes.modoSugerencia()));
        modoCodice.addActionListener(e -> ajustes.modoSugerencia("codice"));
        modoIa.addActionListener(e -> {
            ajustes.modoSugerencia("ia");
            if (ajustes.claveIa().isBlank() && Completar.claveDisponible().isBlank()) {
                pedirClave();
            }
        });
        modos.add(modoCodice);
        modos.add(modoIa);
        edicion.add(modoCodice);
        edicion.add(modoIa);
        edicion.add(item("edicion.claveIa"));
        edicion.addSeparator();
        JCheckBoxMenuItem aprender = new JCheckBoxMenuItem("Aprender de mi código");
        aprender.setToolTipText("Un motor en Python, en este equipo, aprende de lo que abres, guardas y eliges.");
        aprender.setSelected(ajustes.aprender());
        aprender.addActionListener(e -> {
            ajustes.aprender(aprender.isSelected());
            if (aprender.isSelected()) {
                MotorLocal.unico().encender();
            }
        });
        edicion.add(aprender);
        edicion.add(item("edicion.aprendido"));

        JMenu vista = new JMenu("Vista");
        vista.add(item("vista.barra"));
        vista.add(item("vista.mapa"));
        vista.add(item("radar.abrir"));
        vista.add(item("arquitectura.abrir"));
        vista.add(item("tiempo.abrir"));
        vista.add(item("tiempo.pomodoro"));
        vista.add(item("vista.franja"));
        vista.addSeparator();
        vista.add(item("notas.abrir"));
        vista.add(item("cronometro.abrir"));
        vista.add(item("desafios.abrir"));
        vista.add(item("guias.abrir"));
        vista.add(item("ajustes.abrir"));
        vista.add(item("vista.consola"));
        vista.addSeparator();
        vista.add(item("vista.mas"));
        vista.add(item("vista.menos"));
        vista.add(item("vista.normal"));
        vista.add(item("vista.tipografia"));
        vista.addSeparator();
        JMenu temas = new JMenu("Tema");
        ButtonGroup grupoTemas = new ButtonGroup();
        for (codice.tema.Paleta paleta : codice.tema.Paleta.TODAS) {
            JRadioButtonMenuItem opcion = new JRadioButtonMenuItem(paleta.nombre());
            opcion.setSelected(paleta.id().equals(codice.tema.Paleta.actual().id()));
            opcion.addActionListener(e -> {
                ajustes.tema(paleta.id());
                TemaInterfaz.aplicar(paleta);
            });
            grupoTemas.add(opcion);
            temas.add(opcion);
        }
        vista.add(temas);
        vista.add(item("vista.tablero"));
        vista.add(item("vista.sala"));

        JMenu lenguaje = new JMenu("Lenguaje");
        lenguaje.add(item("lenguaje.elegir"));
        lenguaje.addSeparator();
        String grupo = "";
        for (Lenguaje opcion : Lenguaje.values()) {
            if (!opcion.grupo.equals(grupo)) {
                if (!grupo.isEmpty()) {
                    lenguaje.addSeparator();
                }
                grupo = opcion.grupo;
            }
            lenguaje.add(item(opcion.nombre, null, () -> fijarLenguaje(opcion)));
        }

        JMenu paquetes = new JMenu("Complementos");
        paquetes.add(item("complementos"));

        JMenu equipo = new JMenu("Pizarra");
        equipo.add(item("pizarra.abrir"));
        equipo.add(item("equipo.panel"));
        equipo.add(item("pizarra.sincronizar"));

        JMenu github = new JMenu("GitHub");
        github.add(item("github.panel"));
        github.add(item("github.sugerir"));
        github.addSeparator();
        github.add(item("github.resumen"));

        JMenu ejecutar = new JMenu("Ejecutar");
        ejecutar.add(item("ejecutar.archivo"));
        // Mismo atajo que en Vista: sin acelerador aquí para que no se registre dos veces.
        ejecutar.add(item("Mostrar consola", null, this::alternarConsola));
        List<Teclado.Propio> propios = teclado.propios();
        if (!propios.isEmpty()) {
            ejecutar.addSeparator();
            for (Teclado.Propio propio : propios) {
                ejecutar.add(item(propio.nombre(), propio.tecla(), () -> correrPropio(propio)));
            }
        }
        ejecutar.addSeparator();
        ejecutar.add(item("Agregar mi comando…", null, this::mostrarAtajos));

        JMenu ayuda = new JMenu("Ayuda");
        ayuda.add(item("guias.abrir"));
        ayuda.addSeparator();
        ayuda.add(item("ayuda.comandos"));
        ayuda.add(item("ayuda.atajos"));
        if (apoyo.hayAlgo()) {
            ayuda.add(item("ayuda.apoyo"));
        }
        ayuda.add(item("ayuda.acerca"));

        barraMenu.add(archivo);
        barraMenu.add(edicion);
        barraMenu.add(vista);
        barraMenu.add(lenguaje);
        barraMenu.add(paquetes);
        barraMenu.add(github);
        barraMenu.add(equipo);
        barraMenu.add(ejecutar);
        barraMenu.add(ayuda);
        return barraMenu;
    }

    private JMenuItem item(String id) {
        Teclado.Orden orden = ordenPorId(id);
        return item(orden.nombre(), teclado.tecla(orden), orden.accion());
    }

    private void deshacer() {
        accionar(RTextAreaEditorKit.rtaUndoAction);
    }

    private void rehacer() {
        accionar(RTextAreaEditorKit.rtaRedoAction);
    }

    private void accionar(String id) {
        Documento documento = activo();
        if (documento == null) {
            return;
        }
        Action accion = documento.area.getActionMap().get(id);
        if (accion != null) {
            accion.actionPerformed(new ActionEvent(documento.area, ActionEvent.ACTION_PERFORMED, id));
        }
    }

    private void sobreActivo(java.util.function.Consumer<Documento> accion) {
        Documento documento = activo();
        if (documento != null) {
            accion.accept(documento);
        }
    }

    private void acerca() {
        JOptionPane.showMessageDialog(frame,
                "Códice edita código en el escritorio y corre en macOS, Windows y Linux.\n\n"
                        + "Colorea JavaScript, TypeScript, JSX, TSX, Vue, Svelte, HTML,\n"
                        + "CSS, Sass, Less, PHP, Python y Java. Reconoce archivos de Angular,\n"
                        + "React, Tailwind y WordPress por su nombre y su carpeta.\n\n"
                        + "El autocompletado viene encendido. En Edición se apaga,\n"
                        + "o se cambia entre el modo Códice y el modo IA.\n"
                        + "AutoComplete añade fragmentos con campos editables.\n"
                        + "Escribe html5, fn, for, sout o link según el lenguaje,\n"
                        + "elige con Enter y recorre los campos con Tab y Mayús+Tab.\n"
                        + "En Edición puedes ver todos los fragmentos del lenguaje.\n\n"
                        + "La Sala compone música instrumental sin copyright.\n\n"
                        + "Un programa Java, JavaScript o PHP se ejecuta con "
                        + Atajos.texto(KeyEvent.VK_R, false) + ".\n"
                        + "Un proyecto se arranca desde la consola.\n"
                        + "Los complementos se bajan desde GitHub, GitLab o un zip.",
                "Códice", JOptionPane.INFORMATION_MESSAGE);
    }

    private static JMenuItem item(String nombre, javax.swing.KeyStroke atajo, Runnable accion) {
        JMenuItem item = new JMenuItem(nombre);
        if (atajo != null) {
            item.setAccelerator(atajo);
        }
        item.addActionListener(e -> accion.run());
        return item;
    }

    private void error(String mensaje, Exception e) {
        String detalle = e.getMessage() == null ? mensaje : mensaje + "\n" + e.getMessage();
        JOptionPane.showMessageDialog(frame, detalle, "Códice", JOptionPane.ERROR_MESSAGE);
    }

    private static Image icono() {
        return Icono.cargar(512);
    }
}
