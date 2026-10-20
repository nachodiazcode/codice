package codice.ui;

import codice.TemaInterfaz;
import codice.donacion.Donacion;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.URI;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.Timer;

/**
 * «Apoyar a Códice»: qué es, cómo aportar y nada más. Sin contadores ni insistencias; los datos de
 * transferencia se copian con un clic y el enlace de PayPal se abre en el navegador.
 */
final class DialogoApoyo {
    private final JDialog dialogo;
    private final Donacion.Datos datos;

    private DialogoApoyo(Frame padre, Donacion.Datos datos) {
        this.datos = datos;
        dialogo = new JDialog(padre, "Apoyar a Códice", true);
        dialogo.setContentPane(contenido());
        dialogo.pack();
        dialogo.setMinimumSize(new Dimension(520, dialogo.getHeight()));
        dialogo.setLocationRelativeTo(padre);
    }

    static void mostrar(Frame padre, Donacion.Datos datos) {
        if (!datos.hayAlgo()) {
            JOptionPane.showMessageDialog(padre, "Todavía no hay una forma de apoyar configurada.", "Apoyar a Códice",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        new DialogoApoyo(padre, datos).dialogo.setVisible(true);
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));

        JLabel titulo = new JLabel("Apoyar a Códice");
        titulo.setFont(TemaInterfaz.fuenteMarca(20));
        titulo.setForeground(TemaInterfaz.ACENTO);
        JLabel texto = new JLabel("<html><body style='width:440px'>Códice lo hace una persona, con tiempo y cariño. "
                + "Si te sirve y quieres que siga creciendo, puedes aportar lo que te parezca. "
                + "Es totalmente voluntario: nada se bloquea ni cambia si no lo haces.</body></html>");
        texto.setForeground(TemaInterfaz.TEXTO);
        JPanel arriba = new JPanel(new BorderLayout(0, 8));
        arriba.setOpaque(false);
        arriba.add(titulo, BorderLayout.NORTH);
        arriba.add(texto, BorderLayout.CENTER);
        raiz.add(arriba, BorderLayout.NORTH);

        JTabbedPane pestanas = new JTabbedPane();
        if (datos.hayTransferencia()) {
            pestanas.addTab("Transferencia en Chile", panelTransferencia());
        }
        if (datos.hayPaypal()) {
            pestanas.addTab("PayPal", panelPaypal());
        }
        raiz.add(pestanas, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        pie.setOpaque(false);
        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> dialogo.dispose());
        pie.add(cerrar);
        raiz.add(pie, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(cerrar);
        return raiz;
    }

    private JPanel panelTransferencia() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(12, 6, 6, 6));
        int y = 0;
        if (!datos.nombre().isBlank()) {
            y = fila(p, y, "Nombre", datos.nombre());
        }
        y = fila(p, y, "RUT", datos.rutFormateado());
        if (!datos.banco().isBlank()) {
            y = fila(p, y, "Banco", datos.banco());
        }
        if (!datos.cuenta().isBlank()) {
            y = fila(p, y, "Tipo de cuenta", datos.cuenta());
        }
        y = fila(p, y, "Número de cuenta", datos.numeroCuenta());
        if (!datos.correo().isBlank()) {
            y = fila(p, y, "Correo", datos.correo());
        }
        JButton todo = new JButton("Copiar todo");
        todo.addActionListener(e -> copiar(datos.comoTexto(), todo, "Copiar todo"));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = y;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(10, 0, 0, 0);
        p.add(todo, c);
        return p;
    }

    private JPanel panelPaypal() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(14, 8, 8, 8));
        JLabel aviso = new JLabel("<html><body style='width:420px'>Se abre en tu navegador, en la página de PayPal. "
                + "Códice no ve ni guarda nada de tu pago.</body></html>");
        aviso.setForeground(TemaInterfaz.TENUE);
        p.add(aviso, BorderLayout.NORTH);
        JButton donar = new JButton("Donar con PayPal");
        donar.addActionListener(e -> abrirPaypal());
        JPanel boton = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        boton.setOpaque(false);
        boton.add(donar);
        p.add(boton, BorderLayout.CENTER);
        return p;
    }

    private void abrirPaypal() {
        URI uri = Donacion.paypalUri(datos.paypal());
        try {
            if (uri == null || !java.awt.Desktop.isDesktopSupported()) {
                throw new IOException("No se pudo abrir el navegador.");
            }
            java.awt.Desktop.getDesktop().browse(uri);
        } catch (IOException | UnsupportedOperationException e) {
            copiar(datos.paypal(), null, "");
            JOptionPane.showMessageDialog(dialogo, "No pude abrir el navegador. Copié el enlace: pégalo en tu navegador.",
                    "Apoyar a Códice", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private int fila(JPanel p, int y, String etiqueta, String valor) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(4, 0, 4, 14);
        c.gridx = 0;
        JLabel nombre = new JLabel(etiqueta);
        nombre.setForeground(TemaInterfaz.TENUE);
        p.add(nombre, c);
        c.gridx = 1;
        c.weightx = 1;
        JLabel dato = new JLabel(valor);
        dato.setFont(TemaInterfaz.fuenteMono(14));
        dato.setForeground(TemaInterfaz.TEXTO);
        p.add(dato, c);
        c.gridx = 2;
        c.weightx = 0;
        c.insets = new Insets(4, 0, 4, 0);
        JButton copiar = new JButton("Copiar");
        copiar.addActionListener(e -> copiar(valor, copiar, "Copiar"));
        p.add(copiar, c);
        return y + 1;
    }

    private static void copiar(String texto, JButton boton, String original) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(texto), null);
        if (boton != null) {
            boton.setText("¡Copiado!");
            Timer volver = new Timer(1400, e -> boton.setText(original));
            volver.setRepeats(false);
            volver.start();
        }
    }
}
