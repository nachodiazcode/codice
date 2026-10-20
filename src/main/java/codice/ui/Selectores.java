package codice.ui;

import codice.Atajos;
import codice.editor.Lenguaje;
import java.awt.FileDialog;
import java.awt.Frame;
import java.nio.file.Path;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

/** Los diálogos para elegir archivos, carpetas y el formato al guardar. Solo preguntan; no abren ni guardan. */
final class Selectores {
    private Selectores() {
    }

    /** Lo que se eligió antes del «Guardar como»: el tipo de archivo y su fin de línea. */
    record Formato(Lenguaje lenguaje, String finLinea) {
    }

    static Formato formato(Frame padre, Lenguaje lenguaje, String finLinea) {
        JComboBox<Lenguaje> tipos = new JComboBox<>(Lenguaje.values());
        tipos.setSelectedItem(lenguaje);
        tipos.setRenderer((lista, valor, indice, marcado, foco) -> {
            JLabel etiqueta = new JLabel(valor.nombre + "  (" + valor.extension + ")");
            etiqueta.setOpaque(true);
            etiqueta.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
            etiqueta.setBackground(marcado ? lista.getSelectionBackground() : lista.getBackground());
            etiqueta.setForeground(marcado ? lista.getSelectionForeground() : lista.getForeground());
            return etiqueta;
        });
        String[] fines = {"LF  (macOS y Linux)", "CRLF  (Windows)"};
        JComboBox<String> fin = new JComboBox<>(fines);
        fin.setSelectedIndex("\r\n".equals(finLinea) ? 1 : 0);
        JPanel panel = new JPanel(new java.awt.GridLayout(0, 1, 0, 6));
        panel.add(new JLabel("Formato del archivo"));
        panel.add(tipos);
        panel.add(new JLabel("Fin de línea"));
        panel.add(fin);
        int respuesta = JOptionPane.showConfirmDialog(padre, panel, "Guardar como",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (respuesta != JOptionPane.OK_OPTION) {
            return null;
        }
        return new Formato((Lenguaje) tipos.getSelectedItem(), fin.getSelectedIndex() == 1 ? "\r\n" : "\n");
    }

    static Path archivo(Frame padre, Path carpeta, boolean guardar, String sugerido) {
        FileDialog dialogo = new FileDialog(padre, guardar ? "Guardar" : "Abrir archivo",
                guardar ? FileDialog.SAVE : FileDialog.LOAD);
        if (carpeta != null) {
            dialogo.setDirectory(carpeta.toString());
        }
        if (sugerido != null) {
            dialogo.setFile(sugerido);
        }
        dialogo.setVisible(true);
        if (dialogo.getFile() == null) {
            return null;
        }
        return Path.of(dialogo.getDirectory(), dialogo.getFile());
    }

    static Path carpeta(Frame padre, Path actual) {
        if (!Atajos.mac()) {
            JFileChooser selector = new JFileChooser();
            selector.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            selector.setDialogTitle("Abrir carpeta");
            if (actual != null) {
                selector.setCurrentDirectory(actual.toFile());
            }
            if (selector.showOpenDialog(padre) != JFileChooser.APPROVE_OPTION) {
                return null;
            }
            return selector.getSelectedFile().toPath();
        }
        String previo = System.getProperty("apple.awt.fileDialogForDirectories");
        System.setProperty("apple.awt.fileDialogForDirectories", "true");
        try {
            FileDialog dialogo = new FileDialog(padre, "Abrir carpeta", FileDialog.LOAD);
            if (actual != null) {
                dialogo.setDirectory(actual.getParent() == null ? actual.toString() : actual.getParent().toString());
            }
            dialogo.setVisible(true);
            if (dialogo.getFile() == null) {
                return null;
            }
            return Path.of(dialogo.getDirectory(), dialogo.getFile());
        } finally {
            if (previo == null) {
                System.clearProperty("apple.awt.fileDialogForDirectories");
            } else {
                System.setProperty("apple.awt.fileDialogForDirectories", previo);
            }
        }
    }
}
