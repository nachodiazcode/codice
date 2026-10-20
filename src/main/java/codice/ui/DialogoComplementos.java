package codice.ui;

import codice.TemaInterfaz;
import codice.complementos.Catalogo;
import codice.complementos.Gestor;
import codice.complementos.Manifiesto;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/** Catálogo para instalar plantillas y bajar repositorios de GitHub, GitLab o un zip. */
final class DialogoComplementos {
    interface Anfitrion {
        void abrirProyecto(Path carpeta);

        void nuevoDesdePlantilla(String nombreArchivo, String texto);

        /** Abre el Radar de calidad: lo pide el complemento «radar.analizar». */
        default void abrirRadar() {
        }
    }

    private final JDialog dialogo;
    private final Gestor gestor;
    private final Anfitrion anfitrion;
    private final JTextField direccion = new JTextField();
    private final JLabel estado = new JLabel(" ");
    private final JPanel filas = new JPanel();
    private final JButton descargar = new JButton("Descargar");
    private SwingWorker<Gestor.Resultado, Void> tarea;

    private DialogoComplementos(Frame frame, Gestor gestor, Anfitrion anfitrion) {
        this.gestor = gestor;
        this.anfitrion = anfitrion;
        dialogo = new JDialog(frame, "Complementos", true);
        dialogo.setContentPane(contenido());
        dialogo.setSize(680, 680);
        dialogo.setLocationRelativeTo(frame);
        dialogo.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                direccion.requestFocusInWindow();
            }
        });
        reconstruir();
    }

    static void mostrar(Frame frame, Gestor gestor, Anfitrion anfitrion) {
        new DialogoComplementos(frame, gestor, anfitrion).dialogo.setVisible(true);
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(16, 16, 14, 16));

        JLabel titulo = new JLabel("Descargar de GitHub, GitLab o un zip");
        titulo.setForeground(TemaInterfaz.TEXTO);
        titulo.setFont(titulo.getFont().deriveFont(16f));
        JLabel ayuda = new JLabel("usuario/proyecto, https://github.com/… o https://gitlab.com/…");
        ayuda.setForeground(TemaInterfaz.TENUE);
        direccion.putClientProperty("JTextField.placeholderText", "usuario/proyecto");
        direccion.addActionListener(e -> descargar());
        descargar.addActionListener(e -> descargar());
        estado.setForeground(TemaInterfaz.TENUE);

        JPanel campo = new JPanel(new BorderLayout(8, 0));
        campo.setOpaque(false);
        campo.add(direccion, BorderLayout.CENTER);
        campo.add(descargar, BorderLayout.EAST);

        JPanel norte = new JPanel();
        norte.setOpaque(false);
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        titulo.setAlignmentX(0f);
        ayuda.setAlignmentX(0f);
        campo.setAlignmentX(0f);
        estado.setAlignmentX(0f);
        norte.add(titulo);
        norte.add(Box.createVerticalStrut(4));
        norte.add(ayuda);
        norte.add(Box.createVerticalStrut(8));
        norte.add(campo);
        norte.add(Box.createVerticalStrut(6));
        norte.add(estado);

        filas.setLayout(new BoxLayout(filas, BoxLayout.Y_AXIS));
        filas.setBackground(TemaInterfaz.FONDO);
        JScrollPane scroll = new JScrollPane(filas);
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, TemaInterfaz.LINEA));
        scroll.getViewport().setBackground(TemaInterfaz.FONDO);

        JLabel pie = new JLabel("Un complemento instalado solo aporta plantillas. Códice no ejecuta el código descargado.");
        pie.setForeground(TemaInterfaz.TENUE);

        raiz.add(norte, BorderLayout.NORTH);
        raiz.add(scroll, BorderLayout.CENTER);
        raiz.add(pie, BorderLayout.SOUTH);
        return raiz;
    }

    private void reconstruir() {
        filas.removeAll();
        for (Catalogo.Incluido incluido : Catalogo.INCLUIDOS) {
            boolean puesto = gestor.estaInstalado(incluido.id());
            filas.add(fila(incluido.nombre(), incluido.descripcion(), puesto,
                    () -> instalarIncluido(incluido.id()),
                    () -> quitar(incluido.id()),
                    () -> usar(incluido.id())));
        }
        for (Gestor.Instalado instalado : gestor.instalados()) {
            if (instalado.incluido()) {
                continue;
            }
            filas.add(fila(instalado.manifiesto().nombre, instalado.manifiesto().descripcion, true,
                    null, () -> quitar(instalado.id()), () -> usar(instalado.id())));
        }
        filas.add(Box.createVerticalGlue());
        filas.revalidate();
        filas.repaint();
    }

    private JPanel fila(String nombre, String descripcion, boolean instalado, Runnable instalar,
                        Runnable quitar, Runnable usar) {
        JPanel fila = new JPanel(new BorderLayout(12, 0));
        fila.setOpaque(true);
        fila.setBackground(TemaInterfaz.FONDO);
        fila.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, TemaInterfaz.LINEA),
                BorderFactory.createEmptyBorder(8, 4, 8, 4)));
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        JLabel titulo = new JLabel(nombre);
        titulo.setForeground(TemaInterfaz.TEXTO);
        JLabel detalle = new JLabel(descripcion);
        detalle.setForeground(TemaInterfaz.TENUE);
        JPanel texto = new JPanel();
        texto.setOpaque(false);
        texto.setLayout(new BoxLayout(texto, BoxLayout.Y_AXIS));
        titulo.setAlignmentX(0f);
        detalle.setAlignmentX(0f);
        texto.add(titulo);
        texto.add(detalle);
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        acciones.setOpaque(false);
        if (instalado) {
            acciones.add(boton("Usar", usar));
            acciones.add(boton("Quitar", quitar));
        } else if (instalar != null) {
            acciones.add(boton("Instalar", instalar));
        }
        fila.add(texto, BorderLayout.CENTER);
        fila.add(acciones, BorderLayout.EAST);
        return fila;
    }

    private void instalarIncluido(String id) {
        try {
            gestor.instalarIncluido(id);
            decir("Instalado.", TemaInterfaz.TENUE);
            reconstruir();
        } catch (Exception e) {
            decir(mensaje(e), TemaInterfaz.PELIGRO);
        }
    }

    private void quitar(String id) {
        try {
            gestor.quitar(id);
            decir("Quitado.", TemaInterfaz.TENUE);
            reconstruir();
        } catch (Exception e) {
            decir(mensaje(e), TemaInterfaz.PELIGRO);
        }
    }

    private void usar(String id) {
        Gestor.Instalado elegido = null;
        for (Gestor.Instalado instalado : gestor.instalados()) {
            if (instalado.id().equals(id)) {
                elegido = instalado;
                break;
            }
        }
        if (elegido == null) {
            return;
        }
        Manifiesto manifiesto = elegido.manifiesto();
        if ("github.descargar".equals(manifiesto.accion)) {
            direccion.requestFocusInWindow();
            direccion.selectAll();
            decir("Pega usuario/proyecto y pulsa Descargar.", TemaInterfaz.TENUE);
            return;
        }
        if ("radar.analizar".equals(manifiesto.accion)) {
            dialogo.dispose();
            anfitrion.abrirRadar();
            return;
        }
        if (manifiesto.plantillas.isEmpty()) {
            anfitrion.abrirProyecto(elegido.carpeta());
            dialogo.dispose();
            return;
        }
        if (manifiesto.plantillas.size() == 1) {
            abrirPlantilla(elegido.carpeta(), manifiesto.plantillas.get(0));
            return;
        }
        String[] nombres = manifiesto.plantillas.stream().map(Manifiesto.Plantilla::titulo).toArray(String[]::new);
        String elegidoNombre = (String) javax.swing.JOptionPane.showInputDialog(
                dialogo, "Elige una plantilla", "Complementos",
                javax.swing.JOptionPane.PLAIN_MESSAGE, null, nombres, nombres[0]);
        if (elegidoNombre == null) {
            return;
        }
        for (Manifiesto.Plantilla plantilla : manifiesto.plantillas) {
            if (plantilla.titulo().equals(elegidoNombre)) {
                abrirPlantilla(elegido.carpeta(), plantilla);
                return;
            }
        }
    }

    private void abrirPlantilla(Path carpeta, Manifiesto.Plantilla plantilla) {
        Path archivo = carpeta.resolve(plantilla.archivo()).normalize();
        if (!archivo.startsWith(carpeta) || !Files.isRegularFile(archivo)) {
            decir("No encuentro la plantilla.", TemaInterfaz.PELIGRO);
            return;
        }
        try {
            String texto = Files.readString(archivo, StandardCharsets.UTF_8);
            anfitrion.nuevoDesdePlantilla(archivo.getFileName().toString(), texto);
            dialogo.dispose();
        } catch (Exception e) {
            decir(mensaje(e), TemaInterfaz.PELIGRO);
        }
    }

    private void descargar() {
        String texto = direccion.getText().trim();
        if (texto.isEmpty() || tarea != null) {
            return;
        }
        descargar.setEnabled(false);
        decir("Descargando…", TemaInterfaz.TENUE);
        tarea = new SwingWorker<>() {
            @Override
            protected Gestor.Resultado doInBackground() throws Exception {
                return gestor.descargar(texto);
            }

            @Override
            protected void done() {
                tarea = null;
                descargar.setEnabled(true);
                try {
                    Gestor.Resultado resultado = get();
                    if (resultado.clase() == Gestor.Clase.PROYECTO) {
                        dialogo.dispose();
                        anfitrion.abrirProyecto(resultado.ruta());
                        return;
                    }
                    decir("Complemento instalado: " + resultado.manifiesto().nombre, TemaInterfaz.TENUE);
                    reconstruir();
                } catch (Exception e) {
                    decir(mensaje(e), TemaInterfaz.PELIGRO);
                }
            }
        };
        tarea.execute();
    }

    private void decir(String texto, Color color) {
        SwingUtilities.invokeLater(() -> {
            estado.setForeground(color);
            estado.setText(texto);
        });
    }

    private static String mensaje(Throwable error) {
        Throwable causa = error;
        if (error instanceof java.util.concurrent.ExecutionException && error.getCause() != null) {
            causa = error.getCause();
        }
        String texto = causa.getMessage();
        return texto == null || texto.isBlank() ? "No se pudo completar." : texto;
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setFocusable(false);
        boton.addActionListener(e -> accion.run());
        return boton;
    }
}
