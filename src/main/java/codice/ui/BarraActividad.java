package codice.ui;

import codice.TemaInterfaz;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * La columna de íconos a la izquierda, como la barra de actividades de VS Code.
 * Arriba: Archivos, Buscar, GitHub, Pizarra, Ejecutar y Complementos. Abajo: Música y Atajos.
 * El ícono del panel abierto lleva una rayita de color a la izquierda.
 */
final class BarraActividad extends JComponent {
    enum Dibujo { ARCHIVOS, BUSCAR, RAMA, PIZARRA, EQUIPO, EJECUTAR, COMPLEMENTOS, MUSICA, AJUSTES,
        CRONOMETRO, NOTAS, DESAFIOS, GUIAS, DONAR }

    record Item(String id, String nombre, Dibujo dibujo, boolean abajo, Runnable accion) {
    }

    /** Cómo se ven los botones: CLASICO es el ícono suelto; los demás les ponen cuerpo. */
    enum Estilo { CLASICO, BURBUJAS, SELLOS, SEPARADORES }

    private Estilo estilo = Estilo.BURBUJAS;

    Estilo estilo() {
        return estilo;
    }

    void estilo(Estilo nuevo) {
        estilo = nuevo == null ? Estilo.BURBUJAS : nuevo;
        reloj.start();
        repaint();
    }

    private static final int ANCHO = 46;
    private static final int PASO_MAXIMO = 46;
    private static final int PASO_MINIMO = 34;
    private final List<Item> items = new ArrayList<>();
    private final List<double[]> animacion = new ArrayList<>();
    private final Set<String> insignias = new HashSet<>();
    private final Timer reloj;
    private String activo = "";
    private int encima = -1;

    BarraActividad() {
        setPreferredSize(new Dimension(ANCHO, 0));
        setMinimumSize(new Dimension(ANCHO, 0));
        setToolTipText("");
        reloj = new Timer(16, e -> animar());
        MouseAdapter raton = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int i = indice(e.getY());
                if (i != encima) {
                    encima = i;
                    reloj.start();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                encima = -1;
                reloj.start();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int i = indice(e.getY());
                if (i >= 0) {
                    animacion.get(i)[POP] = 1;
                    reloj.start();
                    items.get(i).accion().run();
                }
            }
        };
        addMouseListener(raton);
        addMouseMotionListener(raton);
    }

    void agregar(Item item) {
        items.add(item);
        animacion.add(new double[3]);
        repaint();
    }

    /** Marca el panel abierto; "" si la barra lateral está cerrada. */
    void activo(String id) {
        activo = id == null ? "" : id;
        reloj.start();
    }

    /** Un puntito naranja en el ícono, por ejemplo mientras el cronómetro corre. */
    void insignia(String id, boolean visible) {
        if (visible ? insignias.add(id) : insignias.remove(id)) {
            repaint();
        }
    }

    // Posiciones dentro de cada arreglo de animación: brillo (mouse encima), rebote al hacer clic y marcador activo.
    private static final int BRILLO = 0;
    private static final int POP = 1;
    private static final int MARCA = 2;

    private void animar() {
        boolean movimiento = false;
        for (int i = 0; i < items.size(); i++) {
            double[] a = animacion.get(i);
            double metaBrillo = i == encima ? 1 : 0;
            double metaMarca = items.get(i).id().equals(activo) ? 1 : 0;
            a[BRILLO] += (metaBrillo - a[BRILLO]) * 0.32;
            a[MARCA] += (metaMarca - a[MARCA]) * 0.26;
            a[POP] = Math.max(0, a[POP] - 0.07);
            if (Math.abs(metaBrillo - a[BRILLO]) < 0.01) {
                a[BRILLO] = metaBrillo;
            } else {
                movimiento = true;
            }
            if (Math.abs(metaMarca - a[MARCA]) < 0.01) {
                a[MARCA] = metaMarca;
            } else {
                movimiento = true;
            }
            movimiento |= a[POP] > 0;
        }
        if (!movimiento) {
            reloj.stop();
        }
        repaint();
    }

    private int paso() {
        int n = Math.max(1, items.size());
        return Math.max(PASO_MINIMO, Math.min(PASO_MAXIMO, (getHeight() - 12) / n));
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int i = indice(e.getY());
        return i < 0 ? null : items.get(i).nombre();
    }

    private int indice(int y) {
        int PASO = paso();
        int arriba = 6;
        int abajo = getHeight() - 6;
        int n = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).abajo()) {
                if (y >= arriba + n * PASO && y < arriba + (n + 1) * PASO) {
                    return i;
                }
                n++;
            }
        }
        int m = 0;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).abajo()) {
                if (y < abajo - m * PASO && y >= abajo - (m + 1) * PASO) {
                    return i;
                }
                m++;
            }
        }
        return -1;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(TemaInterfaz.FONDO);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(TemaInterfaz.LINEA);
        g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
        int paso = paso();
        int n = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).abajo()) {
                dibujar(g, i, 6 + n * paso, paso);
                n++;
            }
        }
        int m = 0;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).abajo()) {
                dibujar(g, i, getHeight() - 6 - (m + 1) * paso, paso);
                m++;
            }
        }
        g.dispose();
    }

    /** El cuerpo del botón según el estilo; {@code anim} trae brillo (mouse encima) y marca (panel abierto). */
    private void fondo(Graphics2D g, double cx, double cy, double[] anim) {
        double brillo = anim[BRILLO];
        double marca = anim[MARCA];
        Color reposo = TemaInterfaz.ELEVADO;
        Color relleno = Corazon.mezclar(Corazon.mezclar(reposo, TemaInterfaz.MARCA, brillo), TemaInterfaz.ACENTO, marca);
        switch (estilo) {
            case BURBUJAS -> {
                // Círculo en reposo; al pasar o abrirse se vuelve un cuadrado redondeado.
                double radio = 17 - 6.5 * Math.max(brillo * 0.7, marca);
                g.setColor(relleno);
                g.fill(new RoundRectangle2D.Double(cx - 17, cy - 17, 34, 34, radio * 2, radio * 2));
            }
            case SELLOS -> {
                Path2D sello = new Path2D.Double();
                int pasos = 120;
                for (int k = 0; k <= pasos; k++) {
                    double a = 2 * Math.PI * k / pasos;
                    double r = 16.2 + 1.5 * Math.sin(12 * a) * (1 - 0.55 * marca);
                    double px = cx + Math.cos(a) * r;
                    double py = cy + Math.sin(a) * r;
                    if (k == 0) {
                        sello.moveTo(px, py);
                    } else {
                        sello.lineTo(px, py);
                    }
                }
                sello.closePath();
                g.setColor(relleno);
                g.fill(sello);
                g.setColor(Corazon.mezclar(TemaInterfaz.LINEA, TemaInterfaz.FONDO, marca * 0.35));
                g.setStroke(new BasicStroke(1f));
                g.draw(new Ellipse2D.Double(cx - 12.5, cy - 12.5, 25, 25));
            }
            case SEPARADORES -> {
                // Una pestaña que sale del borde; la abierta se alarga.
                double ancho = 30 + 3 * brillo + 10 * marca;
                g.setColor(relleno);
                g.fill(new RoundRectangle2D.Double(-14, cy - 16, ancho + 14, 32, 22, 22));
            }
            default -> {
            }
        }
    }

    private void dibujar(Graphics2D g, int i, int y, int PASO) {
        Item item = items.get(i);
        double[] anim = animacion.get(i);
        boolean esActivo = item.id().equals(activo);
        double cx = ANCHO / 2.0;
        double cy = y + PASO / 2.0;
        boolean conCuerpo = estilo != Estilo.CLASICO;
        fondo(g, cx, cy, anim);
        // El marcador del panel abierto crece desde el centro como una píldora (solo en el estilo clásico y burbujas).
        if (anim[MARCA] > 0.02 && (estilo == Estilo.CLASICO || estilo == Estilo.BURBUJAS)) {
            double alto = (PASO - 18) * anim[MARCA];
            g.setColor(TemaInterfaz.ACENTO);
            g.fill(new RoundRectangle2D.Double(-2, y + (PASO - alto) / 2, 5, alto, 4, 4));
        }
        Color reposo = Corazon.mezclar(TemaInterfaz.TENUE, TemaInterfaz.TEXTO, anim[BRILLO]);
        // Sobre el relleno naranja de un botón activo, el ícono se oscurece para que se lea.
        Color tinta = conCuerpo ? Corazon.mezclar(reposo, TemaInterfaz.FONDO, anim[MARCA])
                : esActivo ? TemaInterfaz.TEXTO : reposo;
        g.setColor(tinta);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (estilo == Estilo.SEPARADORES) {
            cx = ANCHO / 2.0 - 6 + 6 * anim[MARCA] + 2 * anim[BRILLO];
        }
        // Crece un poco al pasar el mouse y rebota al hacer clic.
        double escala = 1 + 0.12 * anim[BRILLO] - 0.16 * Math.sin(Math.PI * (1 - anim[POP])) * (anim[POP] > 0 ? 1 : 0);
        AffineTransform original = g.getTransform();
        g.translate(cx, cy);
        g.scale(escala, escala);
        if (item.dibujo() == Dibujo.AJUSTES) {
            g.rotate(Math.toRadians(45) * anim[BRILLO]);
        }
        g.translate(-cx, -cy);
        if (insignias.contains(item.id())) {
            g.setColor(TemaInterfaz.ACENTO);
            g.fill(new Ellipse2D.Double(cx + 6, cy - 11, 6, 6));
            g.setColor(tinta);
        }
        switch (item.dibujo()) {
            case ARCHIVOS -> {
                g.draw(new RoundRectangle2D.Double(cx - 5, cy - 7, 11, 14, 2, 2));
                Path2D atras = new Path2D.Double();
                atras.moveTo(cx - 8, cy - 4);
                atras.lineTo(cx - 8, cy + 9);
                atras.lineTo(cx + 2, cy + 9);
                g.draw(atras);
            }
            case BUSCAR -> {
                g.draw(new Ellipse2D.Double(cx - 6, cy - 7, 10, 10));
                g.draw(new Line2D.Double(cx + 2.5, cy + 1.5, cx + 7, cy + 7));
            }
            case RAMA -> {
                g.draw(new Ellipse2D.Double(cx - 7, cy - 9, 5, 5));
                g.draw(new Ellipse2D.Double(cx - 7, cy + 4, 5, 5));
                g.draw(new Ellipse2D.Double(cx + 3, cy - 5, 5, 5));
                g.draw(new Line2D.Double(cx - 4.5, cy - 4, cx - 4.5, cy + 4));
                Path2D curva = new Path2D.Double();
                curva.moveTo(cx + 5.5, cy);
                curva.quadTo(cx + 5.5, cy + 3, cx - 4.5, cy + 3.5);
                g.draw(curva);
            }
            case PIZARRA -> {
                g.draw(new RoundRectangle2D.Double(cx - 8, cy - 7, 16, 14, 3, 3));
                g.draw(new Line2D.Double(cx - 2.7, cy - 7, cx - 2.7, cy + 7));
                g.draw(new Line2D.Double(cx + 2.7, cy - 7, cx + 2.7, cy + 7));
                g.fill(new RoundRectangle2D.Double(cx - 6.4, cy - 4.5, 2.4, 3, 1, 1));
                g.fill(new RoundRectangle2D.Double(cx - 1, cy - 4.5, 2.4, 6, 1, 1));
                g.fill(new RoundRectangle2D.Double(cx + 4.2, cy - 4.5, 2.4, 2, 1, 1));
            }
            case EQUIPO -> {
                Path2D globo = new Path2D.Double();
                globo.append(new RoundRectangle2D.Double(cx - 8, cy - 7, 16, 11, 5, 5), false);
                g.draw(globo);
                Path2D cola = new Path2D.Double();
                cola.moveTo(cx - 4, cy + 4);
                cola.lineTo(cx - 5, cy + 8);
                cola.lineTo(cx, cy + 4);
                g.draw(cola);
                g.fill(new Ellipse2D.Double(cx - 4.6, cy - 2.6, 2.2, 2.2));
                g.fill(new Ellipse2D.Double(cx - 1.1, cy - 2.6, 2.2, 2.2));
                g.fill(new Ellipse2D.Double(cx + 2.4, cy - 2.6, 2.2, 2.2));
            }
            case EJECUTAR -> {
                Path2D play = new Path2D.Double();
                play.moveTo(cx - 5, cy - 7);
                play.lineTo(cx + 7, cy);
                play.lineTo(cx - 5, cy + 7);
                play.closePath();
                g.draw(play);
            }
            case COMPLEMENTOS -> {
                g.draw(new RoundRectangle2D.Double(cx - 8, cy - 1, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Double(cx - 1, cy - 1, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Double(cx - 8, cy - 8, 7, 7, 2, 2));
                g.draw(new RoundRectangle2D.Double(cx + 1.5, cy - 10, 7, 7, 2, 2));
            }
            case MUSICA -> {
                g.draw(new Line2D.Double(cx - 2, cy + 5, cx - 2, cy - 7));
                g.draw(new Line2D.Double(cx - 2, cy - 7, cx + 6, cy - 9));
                g.draw(new Line2D.Double(cx + 6, cy - 9, cx + 6, cy + 3));
                g.fill(new Ellipse2D.Double(cx - 7, cy + 2.5, 5.5, 4.5));
                g.fill(new Ellipse2D.Double(cx + 1, cy + 0.5, 5.5, 4.5));
            }
            case AJUSTES -> {
                for (int k = 0; k < 8; k++) {
                    double a = Math.toRadians(k * 45);
                    g.draw(new Line2D.Double(cx + Math.cos(a) * 5.5, cy + Math.sin(a) * 5.5,
                            cx + Math.cos(a) * 8, cy + Math.sin(a) * 8));
                }
                g.draw(new Ellipse2D.Double(cx - 5.5, cy - 5.5, 11, 11));
                g.draw(new Ellipse2D.Double(cx - 2, cy - 2, 4, 4));
            }
            case CRONOMETRO -> {
                g.draw(new Ellipse2D.Double(cx - 7, cy - 5, 14, 14));
                g.draw(new Line2D.Double(cx - 2.5, cy - 8.5, cx + 2.5, cy - 8.5));
                g.draw(new Line2D.Double(cx, cy - 8.5, cx, cy - 5));
                g.draw(new Line2D.Double(cx, cy + 2, cx + 3.5, cy - 1.5));
                g.draw(new Line2D.Double(cx + 5.5, cy - 4.2, cx + 7.2, cy - 5.9));
            }
            case NOTAS -> {
                Path2D hoja = new Path2D.Double();
                hoja.moveTo(cx - 6, cy - 8);
                hoja.lineTo(cx + 2, cy - 8);
                hoja.lineTo(cx + 6, cy - 4);
                hoja.lineTo(cx + 6, cy + 8);
                hoja.lineTo(cx - 6, cy + 8);
                hoja.closePath();
                g.draw(hoja);
                Path2D doblez = new Path2D.Double();
                doblez.moveTo(cx + 2, cy - 8);
                doblez.lineTo(cx + 2, cy - 4);
                doblez.lineTo(cx + 6, cy - 4);
                g.draw(doblez);
                g.draw(new Line2D.Double(cx - 3, cy, cx + 3, cy));
                g.draw(new Line2D.Double(cx - 3, cy + 3, cx + 3, cy + 3));
                g.draw(new Line2D.Double(cx - 3, cy + 6, cx, cy + 6));
            }
            case DESAFIOS -> {
                Path2D copa = new Path2D.Double();
                copa.moveTo(cx - 5, cy - 8);
                copa.lineTo(cx + 5, cy - 8);
                copa.lineTo(cx + 5, cy - 3);
                copa.quadTo(cx + 5, cy + 2.5, cx, cy + 3);
                copa.quadTo(cx - 5, cy + 2.5, cx - 5, cy - 3);
                copa.closePath();
                g.draw(copa);
                Path2D asaIzquierda = new Path2D.Double();
                asaIzquierda.moveTo(cx - 5, cy - 6);
                asaIzquierda.quadTo(cx - 9.5, cy - 6, cx - 8, cy - 2);
                asaIzquierda.quadTo(cx - 7, cy, cx - 4.6, cy);
                g.draw(asaIzquierda);
                Path2D asaDerecha = new Path2D.Double();
                asaDerecha.moveTo(cx + 5, cy - 6);
                asaDerecha.quadTo(cx + 9.5, cy - 6, cx + 8, cy - 2);
                asaDerecha.quadTo(cx + 7, cy, cx + 4.6, cy);
                g.draw(asaDerecha);
                g.draw(new Line2D.Double(cx, cy + 3, cx, cy + 6.5));
                g.draw(new Line2D.Double(cx - 3, cy + 6.5, cx + 3, cy + 6.5));
                g.draw(new Line2D.Double(cx - 4.5, cy + 9, cx + 4.5, cy + 9));
            }
            case GUIAS -> {
                // Un libro abierto: dos páginas que se curvan hacia el lomo.
                Path2D izquierda = new Path2D.Double();
                izquierda.moveTo(cx, cy - 5);
                izquierda.quadTo(cx - 4, cy - 8, cx - 9, cy - 7);
                izquierda.lineTo(cx - 9, cy + 6);
                izquierda.quadTo(cx - 4, cy + 5, cx, cy + 8);
                izquierda.closePath();
                g.draw(izquierda);
                Path2D derecha = new Path2D.Double();
                derecha.moveTo(cx, cy - 5);
                derecha.quadTo(cx + 4, cy - 8, cx + 9, cy - 7);
                derecha.lineTo(cx + 9, cy + 6);
                derecha.quadTo(cx + 4, cy + 5, cx, cy + 8);
                derecha.closePath();
                g.draw(derecha);
                g.draw(new Line2D.Double(cx - 6.5, cy - 3, cx - 2.5, cy - 2));
                g.draw(new Line2D.Double(cx - 6.5, cy + 0.5, cx - 2.5, cy + 1.5));
                g.draw(new Line2D.Double(cx + 2.5, cy - 2, cx + 6.5, cy - 3));
            }
            case DONAR -> {
                Path2D corazon = new Path2D.Double();
                corazon.moveTo(cx, cy + 8);
                corazon.curveTo(cx - 8.5, cy + 2, cx - 9.5, cy - 4, cx - 5.5, cy - 6.5);
                corazon.curveTo(cx - 2.5, cy - 8.5, cx - 0.4, cy - 6.8, cx, cy - 4);
                corazon.curveTo(cx + 0.4, cy - 6.8, cx + 2.5, cy - 8.5, cx + 5.5, cy - 6.5);
                corazon.curveTo(cx + 9.5, cy - 4, cx + 8.5, cy + 2, cx, cy + 8);
                corazon.closePath();
                if (anim[BRILLO] > 0.02) {
                    Color relleno = TemaInterfaz.ACENTO;
                    g.setColor(new Color(relleno.getRed(), relleno.getGreen(), relleno.getBlue(), (int) (210 * anim[BRILLO])));
                    g.fill(corazon);
                    g.setColor(Corazon.mezclar(tinta, TemaInterfaz.ACENTO, anim[BRILLO]));
                }
                g.draw(corazon);
            }
            default -> {
            }
        }
        g.setTransform(original);
        g.setStroke(new BasicStroke(1f));
    }
}
