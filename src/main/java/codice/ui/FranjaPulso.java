package codice.ui;

import codice.TemaInterfaz;
import codice.tiempo.Entregas;
import codice.tiempo.Finanzas;
import codice.tiempo.Nota;
import codice.tiempo.Pomodoro;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * La franja de pulso: el día de un vistazo, siempre arriba. Proyecto y lo trabajado hoy, el pomodoro en marcha
 * y la próxima entrega. Una línea fina de acento crece con el foco. Un clic abre Tiempo.
 */
final class FranjaPulso extends JPanel {
    private final ServicioTiempo tiempo;
    private final JLabel izquierda = new JLabel(" ");
    private final JLabel centro = new JLabel(" ", JLabel.CENTER);
    private final JLabel derecha = new JLabel(" ", JLabel.RIGHT);
    private double progreso;

    FranjaPulso(ServicioTiempo tiempo, Runnable abrir) {
        super(new BorderLayout(12, 0));
        this.tiempo = tiempo;
        setOpaque(true);
        setPreferredSize(new Dimension(0, 28));
        setBorder(BorderFactory.createEmptyBorder(0, 14, 2, 14));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Abrir Tiempo: notas, pomodoro y valor por hora");
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        izq.setOpaque(false);
        izq.add(izquierda);
        add(izq, BorderLayout.WEST);
        add(centro, BorderLayout.CENTER);
        add(derecha, BorderLayout.EAST);
        MouseAdapter clic = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                abrir.run();
            }
        };
        addMouseListener(clic);
        for (JLabel l : new JLabel[] {izquierda, centro, derecha}) {
            l.addMouseListener(clic);
        }
        pintarColores();
        tiempo.alCambiar(this::refrescar);
        refrescar();
    }

    void pintarColores() {
        setBackground(TemaInterfaz.FONDO);
        izquierda.setForeground(TemaInterfaz.TEXTO);
        centro.setForeground(TemaInterfaz.ACENTO);
        derecha.setForeground(TemaInterfaz.TENUE);
        Font base = izquierda.getFont();
        izquierda.setFont(base.deriveFont(Font.PLAIN, 12f));
        centro.setFont(TemaInterfaz.fuenteMarca(12));
        derecha.setFont(base.deriveFont(Font.PLAIN, 12f));
        repaint();
    }

    private void refrescar() {
        long tarifa = tiempo.almacen().tarifaDe(tiempo.proyecto());
        String hoy = Finanzas.horas(tiempo.hoy());
        String plata = tarifa > 0 ? "  ·  " + Finanzas.dinero(tiempo.valorHoy(), tiempo.almacen().config().moneda()) : "";
        izquierda.setText(tiempo.nombreProyecto() + "   hoy " + hoy + plata);

        Pomodoro p = tiempo.pomodoro();
        Instant ahora = Instant.now();
        if (p.fase() == Pomodoro.Fase.INACTIVO) {
            centro.setText("◦ pomodoro listo");
            progreso = 0;
        } else {
            String nombre = switch (p.fase()) {
                case FOCO -> "FOCO " + p.focoActual() + "/" + p.ajustes().cadaCiclos();
                case PAUSA_LARGA -> "DESCANSO LARGO";
                default -> "DESCANSO";
            };
            centro.setText((p.corriendo() ? "● " : "❚❚ ") + nombre + "  " + Finanzas.reloj(p.restante(ahora)));
            progreso = 1 - (double) p.restante(ahora).toMillis() / Math.max(1, p.duracionDeFase(p.fase()).toMillis());
        }

        Nota n = tiempo.proximaEntrega();
        if (n == null) {
            derecha.setText("sin entregas pendientes");
            derecha.setForeground(TemaInterfaz.TENUE);
        } else {
            LocalDateTime t = LocalDateTime.now();
            Entregas.Estado estado = Entregas.estado(n, t);
            derecha.setText(recortar(n.titulo(), 28) + " · " + Entregas.restante(n, t));
            derecha.setForeground(estado == Entregas.Estado.VENCIDA ? TemaInterfaz.PELIGRO
                    : estado == Entregas.Estado.HOY ? TemaInterfaz.AVISO : TemaInterfaz.TENUE);
        }
        repaint();
    }

    private static String recortar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max - 1) + "…";
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(TemaInterfaz.LINEA);
        g.fillRect(0, getHeight() - 1, getWidth(), 1);
        if (progreso > 0) {
            g.setColor(TemaInterfaz.ACENTO);
            g.fillRect(0, getHeight() - 2, (int) (getWidth() * Math.min(1, progreso)), 2);
        }
    }
}
