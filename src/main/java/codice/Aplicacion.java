package codice;

import codice.ui.Ventana;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

public final class Aplicacion {
    private Aplicacion() {
    }

    public static void main(String[] args) {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "Códice");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        boolean esComprobar = args.length > 0 && "--comprobar".equals(args[0]);
        Ajustes ajustes = new Ajustes();
        if (esComprobar) {
            ajustes.suspender();
        }
        codice.tema.Paleta paleta = esComprobar
                ? codice.tema.Paleta.GRUVBOX
                : codice.tema.Paleta.porId(ajustes.tema());
        codice.tema.Paleta.usar(paleta);
        TemaInterfaz.tipografia(esComprobar ? "mono" : ajustes.tipografia());
        System.setProperty("apple.awt.application.appearance", paleta.claro() ? "light" : "dark");
        if (esComprobar) {
            comprobar(args, ajustes);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            TemaInterfaz.instalar();
            Ventana ventana = new Ventana(ajustes);
            instalarSalida(ventana);
            ventana.mostrar();
            if (args.length > 0) {
                ventana.abrirRuta(Path.of(args[0]));
            } else {
                ventana.restaurarCarpeta();
            }
        });
    }

    private static void instalarSalida(Ventana ventana) {
        if (!Desktop.isDesktopSupported()) {
            return;
        }
        Desktop escritorio = Desktop.getDesktop();
        if (!escritorio.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            return;
        }
        escritorio.setQuitHandler((evento, respuesta) -> {
            if (ventana.cerrarSiPuede()) {
                respuesta.performQuit();
            } else {
                respuesta.cancelQuit();
            }
        });
    }

    /** Abre archivos de ejemplo, revisa el lenguaje y guarda una captura. */
    private static void comprobar(String[] args, Ajustes ajustes) {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("sin pantalla");
            return;
        }
        try {
            Path dir = args.length > 1 ? Path.of(args[1]) : Files.createTempDirectory("codice-demo");
            Files.createDirectories(dir);
            Path jsx = dir.resolve("Contador.jsx");
            Path scss = dir.resolve("estilos.scss");
            Path php = dir.resolve("wp-content/themes/codice/functions.php");
            Path java = dir.resolve("Main.java");
            Files.writeString(jsx, """
                    import { useState } from "react";

                    export function Contador() {
                      const [n, setN] = useState(0);
                      const mensaje = "listo";
                      if (n < 0) return null;
                      return <button onClick={() => setN(n + 1)}>{mensaje} {n}</button>;
                    }
                    """);
            Files.writeString(scss, """
                    .saludo {
                      color: #e0b07a;
                      font-size: 1.2rem;
                      &:hover { color: #e7e3da; }
                    }
                    """);
            Files.createDirectories(php.getParent());
            Files.writeString(php, """
                    <?php
                    function codice_saludo($nombre) {
                      return '<p class="saludo">' . esc_html($nombre) . '</p>';
                    }
                    """);
            Files.writeString(java, """
                    import javax.swing.JFrame;

                    public class Main {
                      public static void main(String[] args) {
                        JFrame ventana = new JFrame("Hola");
                        ventana.setSize(640, 400);
                        ventana.setVisible(true);
                      }
                    }
                    """);
            Ventana[] ref = new Ventana[1];
            SwingUtilities.invokeAndWait(() -> {
                TemaInterfaz.instalar();
                ref[0] = new Ventana(ajustes);
                ref[0].mostrar();
                ref[0].marco().setBounds(40, 40, 1280, 800);
                ref[0].abrirCarpeta(dir);
                ref[0].abrirArchivo(java);
                ref[0].abrirArchivo(scss);
                ref[0].abrirArchivo(php);
                ref[0].abrirArchivo(jsx);
            });
            SwingUtilities.invokeAndWait(() -> {
                ref[0].marco().setAlwaysOnTop(true);
                ref[0].marco().toFront();
            });
            Thread.sleep(500);
            Toolkit.getDefaultToolkit().sync();
            SwingUtilities.invokeAndWait(() -> {
                String etiqueta = ref[0].etiquetaActiva();
                if (!etiqueta.startsWith("JSX|") || !etiqueta.contains("React")) {
                    throw new IllegalStateException("se esperaba JSX · React y hay " + etiqueta);
                }
            });
            Rectangle rect = ref[0].marco().getBounds();
            Robot robot = new Robot();
            BufferedImage captura = robot.createScreenCapture(rect);
            Path png = Path.of(System.getProperty("java.io.tmpdir"), "codice-verificacion.png");
            ImageIO.write(captura, "png", png.toFile());
            System.out.println("codice-ok " + png);
            SwingUtilities.invokeLater(() -> ref[0].mostrarComplementos());
            Thread.sleep(900);
            Window dialogo = null;
            for (Window ventana : Window.getWindows()) {
                if (ventana.isShowing() && ventana instanceof JDialog) {
                    dialogo = ventana;
                    break;
                }
            }
            if (dialogo == null) {
                throw new IllegalStateException("no se abrió el diálogo de complementos");
            }
            BufferedImage capturaDialogo = robot.createScreenCapture(dialogo.getBounds());
            Path pngDialogo = Path.of(System.getProperty("java.io.tmpdir"), "codice-complementos.png");
            ImageIO.write(capturaDialogo, "png", pngDialogo.toFile());
            System.out.println("codice-complementos " + pngDialogo);
            Window cerrar = dialogo;
            SwingUtilities.invokeAndWait(cerrar::dispose);
            SwingUtilities.invokeAndWait(() -> ref[0].marco().dispose());
            System.exit(0);
        } catch (Exception e) {
            e.printStackTrace(System.out);
            System.exit(1);
        }
    }
}
