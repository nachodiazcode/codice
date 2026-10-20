package codice.ui;

import codice.TemaInterfaz;
import codice.tiempo.Cronometro;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.time.Duration;
import java.time.Instant;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** El cronómetro en una ventana chica. Sigue corriendo aunque se cierre: lo guarda quien lo abrió. */
final class VentanaCronometro {
    private static VentanaCronometro abierta;

    private final Cronometro cronometro;
    private final Runnable alCambiar;
    private final JFrame frame = new JFrame("Cronómetro");
    private final JLabel pantalla = new JLabel("00:00.0", SwingConstants.CENTER);
    private final JButton principal = new JButton("Iniciar");
    private final JButton vuelta = new JButton("Vuelta");
    private final JButton reiniciar = new JButton("Reiniciar");
    private final JButton copiar = new JButton("Copiar vueltas");
    private final ModeloVueltas modelo = new ModeloVueltas();
    private final Timer refresco;

    private VentanaCronometro(Frame padre, Cronometro cronometro, Runnable alCambiar) {
        this.cronometro = cronometro;
        this.alCambiar = alCambiar;
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(contenido());
        frame.setSize(420, 520);
        frame.setMinimumSize(new Dimension(360, 400));
        frame.setLocationRelativeTo(padre);
        refresco = new Timer(50, e -> refrescar());
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                refresco.stop();
                abierta = null;
            }
        });
        refresco.start();
        refrescar();
    }

    static void mostrar(Frame padre, Cronometro cronometro, Runnable alCambiar) {
        if (abierta == null) {
            abierta = new VentanaCronometro(padre, cronometro, alCambiar);
        }
        abierta.frame.setVisible(true);
        abierta.frame.toFront();
    }

    private JPanel contenido() {
        JPanel raiz = new JPanel(new BorderLayout(0, 12));
        raiz.setBackground(TemaInterfaz.FONDO);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        pantalla.setFont(TemaInterfaz.fuenteMarca(60));
        pantalla.setForeground(TemaInterfaz.TEXTO);
        raiz.add(pantalla, BorderLayout.NORTH);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        botones.setOpaque(false);
        principal.addActionListener(e -> {
            if (cronometro.corriendo()) {
                cronometro.pausar(Instant.now());
            } else {
                cronometro.iniciar(Instant.now());
            }
            cambio();
        });
        vuelta.addActionListener(e -> {
            cronometro.vuelta(Instant.now());
            cambio();
        });
        reiniciar.addActionListener(e -> {
            cronometro.reiniciar();
            cambio();
        });
        botones.add(principal);
        botones.add(vuelta);
        botones.add(reiniciar);
        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        centro.add(botones, BorderLayout.NORTH);

        JTable tabla = new JTable(modelo);
        tabla.setBackground(TemaInterfaz.FONDO);
        tabla.setForeground(TemaInterfaz.TEXTO);
        tabla.setRowHeight(26);
        tabla.setShowGrid(false);
        tabla.setFillsViewportHeight(true);
        tabla.setDefaultRenderer(Object.class, new RenderVuelta());
        JScrollPane desplazamiento = new JScrollPane(tabla);
        desplazamiento.setBorder(BorderFactory.createLineBorder(TemaInterfaz.LINEA));
        desplazamiento.getViewport().setBackground(TemaInterfaz.FONDO);
        centro.add(desplazamiento, BorderLayout.CENTER);
        raiz.add(centro, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pie.setOpaque(false);
        copiar.addActionListener(e -> {
            StringBuilder sb = new StringBuilder("Vuelta\tParcial\tTotal\n");
            for (Cronometro.Vuelta v : cronometro.vueltas()) {
                sb.append(v.numero()).append('\t').append(Cronometro.formato(v.parcial())).append('\t')
                        .append(Cronometro.formato(v.total())).append('\n');
            }
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
            copiar.setText("¡Copiado!");
            Timer volver = new Timer(1200, ev -> copiar.setText("Copiar vueltas"));
            volver.setRepeats(false);
            volver.start();
        });
        pie.add(copiar);
        raiz.add(pie, BorderLayout.SOUTH);
        return raiz;
    }

    private void cambio() {
        alCambiar.run();
        refrescar();
    }

    private void refrescar() {
        Duration t = cronometro.transcurrido(Instant.now());
        pantalla.setText(Cronometro.formato(t));
        pantalla.setForeground(cronometro.corriendo() ? TemaInterfaz.ACENTO : TemaInterfaz.TEXTO);
        principal.setText(cronometro.corriendo() ? "Pausar" : t.isZero() ? "Iniciar" : "Continuar");
        vuelta.setEnabled(cronometro.corriendo());
        reiniciar.setEnabled(!cronometro.vacio());
        copiar.setEnabled(!cronometro.vueltas().isEmpty());
        if (modelo.getRowCount() != cronometro.vueltas().size()) {
            modelo.fireTableDataChanged();
        }
    }

    private final class ModeloVueltas extends AbstractTableModel {
        private final String[] columnas = {"Vuelta", "Parcial", "Total"};

        @Override
        public int getRowCount() {
            return cronometro.vueltas().size();
        }

        @Override
        public int getColumnCount() {
            return 3;
        }

        @Override
        public String getColumnName(int c) {
            return columnas[c];
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            // Las vueltas más nuevas arriba.
            Cronometro.Vuelta v = cronometro.vueltas().get(cronometro.vueltas().size() - 1 - fila);
            return switch (columna) {
                case 0 -> v;
                case 1 -> Cronometro.formato(v.parcial());
                default -> Cronometro.formato(v.total());
            };
        }
    }

    /** La mejor vuelta en verde y la peor en rojo, como en cualquier cronómetro serio. */
    private final class RenderVuelta extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object valor, boolean sel, boolean foco, int fila,
                                                      int columna) {
            Cronometro.Vuelta v = cronometro.vueltas().get(cronometro.vueltas().size() - 1 - fila);
            super.getTableCellRendererComponent(t, columna == 0 ? "#" + v.numero() : valor, sel, foco, fila, columna);
            setForeground(v.numero() == cronometro.mejor() ? TemaInterfaz.EXITO
                    : v.numero() == cronometro.peor() ? TemaInterfaz.PELIGRO : TemaInterfaz.TEXTO);
            return this;
        }
    }
}
