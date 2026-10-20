package codice.ui;

import codice.Atajos;
import codice.TemaInterfaz;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import codice.tema.Paleta;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Salida de comandos del proyecto: npm, php, java y lo que escriba quien edita. */
final class Consola extends JPanel {
    private final JTextArea salida = new JTextArea();
    private final JTextField comando = new JTextField();
    private final JLabel carpetaEtiqueta = new JLabel("sin carpeta");
    private Path directorio;
    private Process proceso;
    private final AtomicBoolean detenido = new AtomicBoolean(false);

    Consola() {
        super(new BorderLayout());
        setBackground(TemaInterfaz.FONDO);
        setBorder(TemaInterfaz.lineaSuperior());
        setPreferredSize(new Dimension(0, 190));
        carpetaEtiqueta.setForeground(TemaInterfaz.ACENTO);
        carpetaEtiqueta.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 8));
        comando.putClientProperty("JTextField.placeholderText", "npm start, php -S localhost:8000, java Main.java");
        comando.setFont(TemaInterfaz.fuenteMono(13));
        comando.addActionListener(e -> ejecutar(comando.getText()));
        salida.setEditable(false);
        salida.setLineWrap(true);
        salida.setWrapStyleWord(true);
        salida.setFont(TemaInterfaz.fuenteMono(12));
        salida.setBackground(new java.awt.Color(0x161513));
        salida.setForeground(TemaInterfaz.TEXTO);
        salida.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JButton ejecutar = boton("Ejecutar", () -> ejecutar(comando.getText()));
        JButton detener = boton("Detener", this::detener);
        JPanel norte = new JPanel(new BorderLayout(6, 0));
        norte.setOpaque(true);
        norte.setBackground(TemaInterfaz.FONDO);
        norte.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 8));
        norte.add(carpetaEtiqueta, BorderLayout.WEST);
        norte.add(comando, BorderLayout.CENTER);
        JPanel acciones = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0));
        acciones.setOpaque(false);
        acciones.add(ejecutar);
        acciones.add(detener);
        norte.add(acciones, BorderLayout.EAST);
        JScrollPane scroll = new JScrollPane(salida);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(salida.getBackground());
        add(norte, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        setVisible(false);
    }

    void repintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(TemaInterfaz.lineaSuperior());
        carpetaEtiqueta.setForeground(TemaInterfaz.ACENTO);
        salida.setBackground(Paleta.actual().pozo());
        salida.setForeground(TemaInterfaz.TEXTO);
        for (java.awt.Component hijo : getComponents()) {
            if (hijo instanceof JPanel panel) {
                panel.setBackground(TemaInterfaz.FONDO);
            }
            if (hijo instanceof JScrollPane scroll) {
                scroll.getViewport().setBackground(salida.getBackground());
            }
        }
    }

    void fijarDirectorio(Path directorio) {
        this.directorio = directorio;
        if (directorio == null) {
            carpetaEtiqueta.setText("sin carpeta");
        } else {
            Path nombre = directorio.getFileName();
            carpetaEtiqueta.setText(nombre == null ? directorio.toString() : nombre.toString());
            carpetaEtiqueta.setToolTipText(directorio.toString());
        }
    }

    boolean ocupada() {
        return proceso != null && proceso.isAlive();
    }

    void mostrar() {
        setVisible(true);
        revalidate();
        comando.requestFocusInWindow();
    }

    void nota(String texto) {
        agregar(texto.endsWith("\n") ? texto : texto + "\n");
        setVisible(true);
        revalidate();
    }

    void ejecutar(String linea) {
        if (linea == null || linea.isBlank()) {
            return;
        }
        if (ocupada()) {
            agregar("\nYa hay un proceso en marcha. Detenlo antes de ejecutar otro.\n");
            setVisible(true);
            return;
        }
        Path cwd = directorio;
        if (cwd == null || !Files.isDirectory(cwd)) {
            cwd = Path.of(System.getProperty("user.dir"));
        }
        agregar("\n$ " + linea + "\n");
        setVisible(true);
        detenido.set(false);
        ProcessBuilder pb;
        if (Atajos.windows()) {
            pb = new ProcessBuilder("cmd.exe", "/c", linea);
        } else {
            String shell = Files.isExecutable(Path.of("/bin/zsh")) ? "/bin/zsh" : "/bin/bash";
            pb = new ProcessBuilder(shell, "-lc", linea);
        }
        pb.directory(cwd.toFile());
        pb.redirectErrorStream(true);
        try {
            proceso = pb.start();
        } catch (IOException e) {
            agregar("No se pudo arrancar: " + e.getMessage() + "\n");
            return;
        }
        Process enCurso = proceso;
        Thread hilo = new Thread(() -> leer(enCurso), "codice-consola");
        hilo.setDaemon(true);
        hilo.start();
    }

    void detener() {
        Process enCurso = proceso;
        if (enCurso == null || !enCurso.isAlive()) {
            return;
        }
        detenido.set(true);
        enCurso.destroy();
        Thread mata = new Thread(() -> {
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (enCurso.isAlive()) {
                enCurso.destroyForcibly();
            }
        }, "codice-detener");
        mata.setDaemon(true);
        mata.start();
    }

    private void leer(Process enCurso) {
        try (BufferedReader lector = new BufferedReader(
                new InputStreamReader(enCurso.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = lector.readLine()) != null) {
                agregar(linea + "\n");
            }
        } catch (IOException e) {
            agregar(e.getMessage() + "\n");
        }
        try {
            int codigo = enCurso.waitFor();
            if (detenido.get()) {
                agregar("[proceso detenido]\n");
            } else {
                agregar("[proceso terminado: " + codigo + "]\n");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void agregar(String texto) {
        SwingUtilities.invokeLater(() -> {
            salida.append(texto);
            if (salida.getDocument().getLength() > 200_000) {
                try {
                    salida.getDocument().remove(0, 80_000);
                } catch (javax.swing.text.BadLocationException ignored) {
                    salida.setText("");
                }
            }
            salida.setCaretPosition(salida.getDocument().getLength());
        });
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setFocusable(false);
        boton.addActionListener(e -> accion.run());
        return boton;
    }
}
