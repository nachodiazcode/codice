package codice.ui;

import codice.TemaInterfaz;
import codice.editor.Oficio;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/** Pregunta con qué lenguaje o framework se quiere empezar. */
final class DialogoOficio {
    private DialogoOficio() {
    }

    static Oficio elegir(Frame frame) {
        JDialog dialogo = new JDialog(frame, "Qué quieres programar", true);
        DefaultListModel<Oficio> modelo = new DefaultListModel<>();
        for (Oficio oficio : Oficio.values()) {
            modelo.addElement(oficio);
        }
        JList<Oficio> lista = new JList<>(modelo);
        lista.setBackground(TemaInterfaz.EDITOR);
        lista.setForeground(TemaInterfaz.TEXTO);
        lista.setSelectionBackground(TemaInterfaz.MARCA);
        lista.setSelectionForeground(TemaInterfaz.TEXTO);
        lista.setFixedCellHeight(28);
        lista.setCellRenderer((list, valor, index, selected, focus) -> {
            JLabel etiqueta = new JLabel(valor.nombre);
            etiqueta.setOpaque(true);
            etiqueta.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            etiqueta.setBackground(selected ? TemaInterfaz.MARCA : TemaInterfaz.EDITOR);
            etiqueta.setForeground(TemaInterfaz.TEXTO);
            return etiqueta;
        });
        JLabel detalle = new JLabel(" ");
        detalle.setForeground(TemaInterfaz.TENUE);
        detalle.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
        lista.addListSelectionListener(e -> {
            Oficio oficio = lista.getSelectedValue();
            detalle.setText(oficio == null ? " " : oficio.detalle);
        });
        lista.setSelectedIndex(0);
        Oficio[] elegido = new Oficio[1];
        JButton usar = new JButton("Usar este");
        usar.addActionListener(e -> {
            elegido[0] = lista.getSelectedValue();
            dialogo.dispose();
        });
        lista.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && lista.getSelectedValue() != null) {
                    elegido[0] = lista.getSelectedValue();
                    dialogo.dispose();
                }
            }
        });
        JPanel raiz = new JPanel(new BorderLayout(0, 8));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JLabel titulo = new JLabel("Lenguaje o framework");
        titulo.setForeground(TemaInterfaz.TEXTO);
        raiz.add(titulo, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setPreferredSize(new Dimension(360, 320));
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, TemaInterfaz.LINEA));
        scroll.getViewport().setBackground(TemaInterfaz.EDITOR);
        JPanel sur = new JPanel(new BorderLayout());
        sur.setOpaque(false);
        sur.add(detalle, BorderLayout.CENTER);
        sur.add(usar, BorderLayout.EAST);
        raiz.add(scroll, BorderLayout.CENTER);
        raiz.add(sur, BorderLayout.SOUTH);
        dialogo.setContentPane(raiz);
        dialogo.pack();
        dialogo.setLocationRelativeTo(frame);
        dialogo.setVisible(true);
        return elegido[0];
    }
}
