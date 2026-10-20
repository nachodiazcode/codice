package codice.ui;

import codice.Ajustes;
import codice.TemaInterfaz;
import codice.resumen.Correo;
import codice.resumen.ResumenSemanal;
import codice.tiempo.Reportes;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.time.LocalDate;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

/**
 * «Resumen semanal»: la vista previa del correo, a quién va y el interruptor para que Códice lo prepare
 * cada viernes. Nunca envía: abre el borrador en el programa de correo y la persona aprieta «Enviar».
 */
final class VentanaResumen {
    private static VentanaResumen abierta;

    private final JDialog dialogo;
    private final Ajustes ajustes;
    private final Function<LocalDate, ResumenSemanal.Texto> generador;
    private final JTextArea vista = new JTextArea(22, 64);
    private final JTextField para = new JTextField(24);
    private final JLabel estado = new JLabel(" ");
    private final JComboBox<String> semana = new JComboBox<>(new String[] {"Esta semana", "La semana pasada"});
    private ResumenSemanal.Texto actual;

    private VentanaResumen(Frame padre, Ajustes ajustes, Function<LocalDate, ResumenSemanal.Texto> generador) {
        this.ajustes = ajustes;
        this.generador = generador;
        dialogo = new JDialog(padre, "Resumen semanal", false);
        dialogo.setContentPane(contenido());
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(560, 480));
        dialogo.setLocationRelativeTo(padre);
    }

    /** Abre (o trae al frente) el resumen; con {@code pasada} muestra la semana anterior. */
    static void mostrar(Frame padre, Ajustes ajustes, Function<LocalDate, ResumenSemanal.Texto> generador,
                        boolean pasada) {
        if (abierta == null || !abierta.dialogo.isDisplayable()) {
            abierta = new VentanaResumen(padre, ajustes, generador);
        }
        abierta.semana.setSelectedIndex(pasada ? 1 : 0);
        abierta.calcular();
        abierta.dialogo.setVisible(true);
        abierta.dialogo.toFront();
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 10));
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
        raiz.setBackground(TemaInterfaz.FONDO);

        JLabel titulo = new JLabel("<html><b>Tu semana, en un correo</b><br><small>Commits por tipo, horas, valor"
                + " en tu moneda y entregas. Se abre como borrador: tú decides si lo envías.</small></html>");
        titulo.setForeground(TemaInterfaz.TEXTO);
        semana.addActionListener(e -> calcular());
        JPanel cabeza = new JPanel(new BorderLayout(10, 0));
        cabeza.setOpaque(false);
        cabeza.add(titulo, BorderLayout.CENTER);
        cabeza.add(semana, BorderLayout.EAST);
        raiz.add(cabeza, BorderLayout.NORTH);

        vista.setEditable(false);
        vista.setFont(TemaInterfaz.fuenteMono(12));
        vista.setBackground(TemaInterfaz.ELEVADO);
        vista.setForeground(TemaInterfaz.TEXTO);
        vista.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane scroll = new JScrollPane(vista);
        scroll.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        raiz.add(scroll, BorderLayout.CENTER);

        para.setText(ajustes.resumenCorreo());
        para.putClientProperty("JTextField.placeholderText", "tu@correo.com");
        JCheckBox cadaViernes = new JCheckBox("Prepararlo cada viernes por la tarde", ajustes.resumenSemanal());
        cadaViernes.setOpaque(false);
        cadaViernes.setForeground(TemaInterfaz.TEXTO);
        cadaViernes.addActionListener(e -> {
            ajustes.resumenSemanal(cadaViernes.isSelected());
            avisar(cadaViernes.isSelected() ? "Listo: el viernes te aviso con el borrador preparado."
                    : "Resumen automático desactivado.");
        });
        JButton copiar = new JButton("Copiar");
        copiar.addActionListener(e -> copiar());
        JButton abrir = new JButton("Abrir borrador ✉");
        abrir.putClientProperty("JButton.buttonType", "roundRect");
        abrir.addActionListener(e -> abrirBorrador());
        dialogo.getRootPane().setDefaultButton(abrir);

        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fila.setOpaque(false);
        JLabel etiqueta = new JLabel("Para:");
        etiqueta.setForeground(TemaInterfaz.TENUE);
        fila.add(etiqueta);
        fila.add(para);
        fila.add(cadaViernes);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        botones.setOpaque(false);
        botones.add(copiar);
        botones.add(abrir);
        estado.setForeground(TemaInterfaz.TENUE);
        estado.setFont(estado.getFont().deriveFont(11f));
        JPanel pie = new JPanel(new BorderLayout(0, 8));
        pie.setOpaque(false);
        pie.add(fila, BorderLayout.NORTH);
        pie.add(estado, BorderLayout.CENTER);
        pie.add(botones, BorderLayout.EAST);
        raiz.add(pie, BorderLayout.SOUTH);
        return raiz;
    }

    private LocalDate lunes() {
        LocalDate esta = Reportes.lunes(LocalDate.now());
        return semana.getSelectedIndex() == 1 ? esta.minusWeeks(1) : esta;
    }

    private void calcular() {
        LocalDate lunes = lunes();
        vista.setText("Leyendo commits y horas…");
        new SwingWorker<ResumenSemanal.Texto, Void>() {
            @Override
            protected ResumenSemanal.Texto doInBackground() {
                return generador.apply(lunes);
            }

            @Override
            protected void done() {
                try {
                    actual = get();
                    vista.setText("Asunto: " + actual.asunto() + "\n\n" + actual.cuerpo());
                    vista.setCaretPosition(0);
                } catch (Exception e) {
                    actual = null;
                    vista.setText("No pude armar el resumen: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void copiar() {
        if (actual == null) {
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(actual.asunto() + "\n\n" + actual.cuerpo()), null);
        avisar("Copiado al portapapeles.");
    }

    private void abrirBorrador() {
        if (actual == null) {
            return;
        }
        String direccion = para.getText().strip();
        if (!direccion.isEmpty() && !Correo.valido(direccion)) {
            avisar("Esa dirección no parece un correo.");
            para.requestFocusInWindow();
            return;
        }
        ajustes.resumenCorreo(direccion);
        boolean completo = Correo.cabe(actual.cuerpo());
        if (!completo) {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(actual.cuerpo()), null);
        }
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.MAIL)) {
                throw new UnsupportedOperationException();
            }
            Desktop.getDesktop().mail(Correo.borrador(direccion, actual.asunto(), actual.cuerpo()));
            avisar(completo ? "Borrador abierto en tu programa de correo."
                    : "Borrador abierto. Era largo: el resumen completo quedó copiado para pegarlo.");
        } catch (Exception e) {
            copiar();
            avisar("No encontré un programa de correo: el resumen quedó copiado para pegarlo donde quieras.");
        }
    }

    private void avisar(String texto) {
        estado.setText(texto);
    }
}
