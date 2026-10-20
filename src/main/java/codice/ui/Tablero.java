package codice.ui;

import codice.TemaInterfaz;
import codice.tema.Paleta;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.Timer;

/**
 * Tablero bajo el editor, en módulos como un rack de audio: un panel de hexágonos que se
 * enciende al escribir, el estado en palabras, letra y volumen, y una palanca para cambiar
 * de tema.
 * Todo se dibuja con los colores del tema activo.
 */
final class Tablero extends JComponent {
    interface Host {
        int fuente();

        void fuente(int puntos);

        void tema(int paso);

        /** Hay algún archivo con cambios sin guardar. */
        boolean sinGuardar();

        /** Commits sin subir, o -1 si la carpeta no usa git. */
        int porSubir();

        /** Archivos con cambios en git, o -1 si la carpeta no usa git. */
        int cambiosGit();

        boolean iaActiva();
    }

    private static final int ALTO = 58;
    private static final int FILAS = 3;
    private static final int COLUMNAS = 11;
    private static final int LETRA_MIN = 10;
    private static final int LETRA_MAX = 24;

    private final Host host;
    private final float[] brillo = new float[FILAS * COLUMNAS];
    private final int[] tono = new int[FILAS * COLUMNAS];
    private final Timer animacion;
    private final Timer sondeo;
    private final Timer latido;
    private long barridoDesde = -1;
    private long ultimaTecla;
    private static final int BARRIDO_MS = 1100;
    private int pulsaciones;

    private float palanca;
    private boolean palancaTomada;
    private long parpadeoHasta;
    private int palancaDesde;
    private String deslizando;

    private boolean sinGuardar;
    private int porSubir = -1;
    private int cambiosGit = -1;
    private boolean ia;

    private Rectangle hexRect = new Rectangle();
    private final Rectangle[] leds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private Rectangle letraRect = new Rectangle();
    private Rectangle volumenRect = new Rectangle();
    private Rectangle palancaRect = new Rectangle();

    Tablero(Host host) {
        this.host = host;
        setPreferredSize(new Dimension(0, ALTO));
        setMinimumSize(new Dimension(0, ALTO));
        setOpaque(true);
        setToolTipText("");
        animacion = new Timer(33, e -> paso());
        sondeo = new Timer(700, e -> sondear());
        sondeo.start();
        // Cada 4 segundos, una onda de luz recorre las teclas, como el barrido de una consola vieja.
        latido = new Timer(4000, e -> barrer());
        latido.start();

        MouseAdapter raton = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Point p = e.getPoint();
                if (palancaRect.contains(p)) {
                    palancaTomada = true;
                    palancaDesde = p.x;
                } else if (letraRect.contains(p)) {
                    deslizando = "letra";
                    deslizar(p);
                } else if (volumenRect.contains(p)) {
                    deslizando = "volumen";
                    deslizar(p);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point p = e.getPoint();
                if (palancaTomada) {
                    palanca = Math.max(-1f, Math.min(1f, (p.x - palancaDesde) / 22f));
                    repaint();
                } else if (deslizando != null) {
                    deslizar(p);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (palancaTomada) {
                    palancaTomada = false;
                    if (Math.abs(palanca) > 0.6f) {
                        host.tema(palanca > 0 ? 1 : -1);
                        parpadeoHasta = System.currentTimeMillis() + 5000;
                    }
                    animar();
                }
                deslizando = null;
            }
        };
        addMouseListener(raton);
        addMouseMotionListener(raton);
    }

    /** Llega una tecla: se enciende un hexágono. */
    void tecla(char c) {
        pulsaciones++;
        ultimaTecla = System.currentTimeMillis();
        int n = brillo.length;
        int i = Math.floorMod(c * 7 + pulsaciones * 5, n);
        brillo[i] = 1f;
        tono[i] = Math.floorMod(c + pulsaciones, 5);
        // Los vecinos se encienden un poco, como luz que se derrama.
        for (int d : new int[] {-1, 1, -COLUMNAS, COLUMNAS}) {
            int j = i + d;
            if (j >= 0 && j < n) {
                brillo[j] = Math.max(brillo[j], 0.35f);
                tono[j] = tono[i];
            }
        }
        animar();
    }

    private void barrer() {
        // Mientras escribes, las teclas ya brillan solas: el barrido espera.
        if (!isShowing() || System.currentTimeMillis() - ultimaTecla < 2000) {
            return;
        }
        barridoDesde = System.currentTimeMillis();
        animar();
    }

    private void deslizar(Point p) {
        Rectangle r = "letra".equals(deslizando) ? letraRect : volumenRect;
        float t = Math.max(0f, Math.min(1f, (p.x - r.x - 6) / (float) (r.width - 12)));
        if ("letra".equals(deslizando)) {
            int puntos = Math.round(LETRA_MIN + t * (LETRA_MAX - LETRA_MIN));
            if (puntos != host.fuente()) {
                host.fuente(puntos);
            }
        } else {
            codice.sala.Reproductor.unico().volumen(t);
        }
        repaint();
    }

    private void animar() {
        if (!animacion.isRunning()) {
            animacion.start();
        }
    }

    private void paso() {
        boolean vivo = false;
        if (barridoDesde >= 0) {
            long t = System.currentTimeMillis() - barridoDesde;
            if (t > BARRIDO_MS) {
                barridoDesde = -1;
            } else {
                // La onda avanza columna por columna; cada fila con su color.
                float frente = t / (float) BARRIDO_MS * (COLUMNAS + 2);
                for (int f = 0; f < FILAS; f++) {
                    for (int c = 0; c < COLUMNAS; c++) {
                        float d = Math.abs(frente - c - f * 0.5f);
                        if (d < 1f) {
                            int i = f * COLUMNAS + c;
                            float luz = 0.55f * (1f - d);
                            if (luz > brillo[i]) {
                                brillo[i] = luz;
                                tono[i] = (c + f) % 5;
                            }
                        }
                    }
                }
                vivo = true;
            }
        }
        for (int i = 0; i < brillo.length; i++) {
            if (brillo[i] > 0.01f) {
                brillo[i] *= 0.9f;
                vivo = true;
            } else {
                brillo[i] = 0f;
            }
        }
        if (!palancaTomada && Math.abs(palanca) > 0.01f) {
            palanca *= 0.72f;
            vivo = true;
        } else if (!palancaTomada) {
            palanca = 0f;
        }
        if (System.currentTimeMillis() < parpadeoHasta) {
            vivo = true;
        }
        repaint();
        if (!vivo) {
            animacion.stop();
        }
    }

    private void sondear() {
        if (!isShowing()) {
            return;
        }
        boolean a = host.sinGuardar();
        int b = host.porSubir();
        int c = host.cambiosGit();
        boolean d = host.iaActiva();
        if (a != sinGuardar || b != porSubir || c != cambiosGit || d != ia) {
            sinGuardar = a;
            porSubir = b;
            cambiosGit = c;
            ia = d;
            repaint();
        }
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Point p = e.getPoint();
        if (hexRect.contains(p)) {
            return "Se enciende mientras escribes.";
        }
        if (leds[0].contains(p)) {
            return sinGuardar ? "Hay cambios sin guardar (⌘S)." : "Todo guardado.";
        }
        if (leds[1].contains(p)) {
            if (porSubir < 0) {
                return "Esta carpeta no usa git.";
            }
            return porSubir > 0 ? porSubir + " commit(s) sin subir a GitHub."
                    : cambiosGit > 0 ? cambiosGit + " archivo(s) con cambios sin commit." : "Al día con GitHub.";
        }
        if (leds[2].contains(p)) {
            return ia ? "La IA local está aprendiendo de tu código." : "La IA local está apagada.";
        }
        if (letraRect.contains(p)) {
            return "Tamaño de la letra: " + host.fuente() + " px. Arrastra.";
        }
        if (volumenRect.contains(p)) {
            return "Volumen de la Sala de música. Arrastra.";
        }
        if (palancaRect.contains(p)) {
            return "Palanca de tema: llévala a un lado y suéltala. La lucecita avisa el cambio.";
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Paleta p = Paleta.actual();
        int w = getWidth();
        int h = getHeight();
        g.setColor(TemaInterfaz.FONDO);
        g.fillRect(0, 0, w, h);
        g.setColor(TemaInterfaz.LINEA);
        g.drawLine(0, 0, w, 0);
        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));

        // Primero se dibuja «en el aire» para medir el ancho; después, centrado.
        Graphics2D aire = MEDIDA.createGraphics();
        aire.setFont(g.getFont());
        int ancho = componer(aire, p, 0);
        aire.dispose();
        componer(g, p, Math.max(12, (w - ancho) / 2));
        g.dispose();
    }

    private static final java.awt.image.BufferedImage MEDIDA =
            new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    private static final int MARGEN = 7;
    private static final int SEPARACION = 10;

    /** Una pieza del tablero: se puede medir (sin dibujar) o dibujar desde x. Devuelve dónde termina. */
    private interface Pieza {
        int poner(Graphics2D g, Paleta p, int x, boolean dibujar);
    }

    /** Cuatro módulos en fila: teclas, estado, controles y mandos. Devuelve el ancho total. */
    private int componer(Graphics2D g, Paleta p, int x0) {
        Pieza[] piezas = {this::hexagonos, this::estado, this::controles, this::mandos};
        // Todos los módulos miden lo mismo: el ancho del más grande. Cada contenido va centrado.
        int[] anchos = new int[piezas.length];
        int mayor = 0;
        for (int k = 0; k < piezas.length; k++) {
            anchos[k] = piezas[k].poner(g, p, 0, false);
            mayor = Math.max(mayor, anchos[k]);
        }
        int caja = mayor + 28;
        int x = x0;
        for (int k = 0; k < piezas.length; k++) {
            modulo(g, x, caja);
            piezas[k].poner(g, p, x + (caja - anchos[k]) / 2, true);
            x += caja + (k < piezas.length - 1 ? SEPARACION : 0);
        }
        return x - x0;
    }

    /** La caja de un módulo: borde fino y esquinas suaves. */
    private void modulo(Graphics2D g, int x, int ancho) {
        RoundRectangle2D caja = new RoundRectangle2D.Double(x + 0.5, MARGEN + 0.5, ancho - 1,
                ALTO - MARGEN * 2 - 1, 10, 10);
        g.setColor(mezclar(TemaInterfaz.FONDO, TemaInterfaz.TEXTO, Paleta.actual().claro() ? 0.025f : 0.035f));
        g.fill(caja);
        g.setColor(TemaInterfaz.LINEA);
        g.draw(caja);
    }

    private int hexagonos(Graphics2D g, Paleta p, int x, boolean dibujar) {
        double r = 5.4;
        double ancho = Math.sqrt(3) * r + 1.5;
        double alto = r * 1.5 + 1.1;
        int ancho2 = (int) Math.ceil(COLUMNAS * ancho + ancho / 2 + r);
        double y0 = (ALTO - (FILAS - 1) * alto - 2 * r) / 2.0;
        if (dibujar) {
            Color[] base = {p.clave(), p.cadena(), p.numero(), p.funcion(), p.clave2()};
            Color[] tonos = new Color[base.length];
            Color[] neones = new Color[base.length];
            for (int k = 0; k < base.length; k++) {
                tonos[k] = pastel(base[k]);
                neones[k] = neon(base[k]);
            }
            for (int f = 0; f < FILAS; f++) {
                for (int c = 0; c < COLUMNAS; c++) {
                    double cx = x + r + c * ancho + (f % 2) * ancho / 2;
                    double cy = y0 + r + f * alto;
                    int i = f * COLUMNAS + c;
                    Color luz = neones[tono[i]];
                    float b = Math.min(1f, brillo[i]);
                    Color apagado = mezclar(TemaInterfaz.FONDO, tonos[(f + c) % tonos.length], apagado());
                    if (b > 0.15f) {
                        g.setColor(new Color(luz.getRed(), luz.getGreen(), luz.getBlue(), (int) (80 * b)));
                        g.fill(hexagono(cx, cy, r + 2.6));
                    }
                    g.setColor(mezclar(apagado, luz, b));
                    g.fill(hexagono(cx, cy, r));
                }
            }
        }
        hexRect = new Rectangle(x, MARGEN, ancho2, ALTO - MARGEN * 2);
        return x + ancho2;
    }

    private int estadoAncho;

    /** Tres renglones: una luz y su estado dicho en palabras. */
    private int estado(Graphics2D g, Paleta p, int x, boolean dibujar) {
        String[] textos = {
            sinGuardar ? "Sin guardar" : "Guardado",
            porSubir < 0 ? "Sin git" : porSubir > 0 ? "GitHub ↑" + porSubir
                    : cambiosGit > 0 ? "GitHub · " + cambiosGit + " cambios" : "GitHub al día",
            ia ? "IA local" : "IA apagada"
        };
        Color[] colores = {
            neon(sinGuardar ? p.numero() : p.cadena()),
            neon(porSubir > 0 ? p.clave() : cambiosGit > 0 ? p.numero() : p.cadena()),
            neon(p.clave2())
        };
        boolean[] encendidas = {true, porSubir >= 0, ia};
        // Ancho fijo: que el módulo no cambie de tamaño cuando cambia el texto.
        estadoAncho = 14 + g.getFontMetrics().stringWidth("GitHub · 99 cambios");
        int renglon = 13;
        int y0 = (ALTO - renglon * 3) / 2;
        for (int i = 0; i < 3; i++) {
            int cy = y0 + i * renglon + renglon / 2;
            if (dibujar) {
                Color c = colores[i];
                if (encendidas[i]) {
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 70));
                    g.fill(new Ellipse2D.Double(x - 3, cy - 6.5, 13, 13));
                    g.setColor(c);
                } else {
                    // Apagada: gris neutro, para que no parezca medio encendida.
                    g.setColor(mezclar(TemaInterfaz.FONDO, TemaInterfaz.TENUE, 0.35f));
                }
                g.fill(new Ellipse2D.Double(x, cy - 3.5, 7, 7));
                g.setColor(encendidas[i] ? TemaInterfaz.TEXTO : TemaInterfaz.TENUE);
                g.drawString(textos[i], x + 14, cy + g.getFontMetrics().getAscent() / 2 - 1);
            }
            leds[i] = new Rectangle(x - 4, cy - renglon / 2, estadoAncho + 8, renglon);
        }
        return x + estadoAncho;
    }

    /** Letra y volumen: deslizadores horizontales con su valor al lado. */
    private int controles(Graphics2D g, Paleta p, int x, boolean dibujar) {
        int etiqueta = Math.max(g.getFontMetrics().stringWidth("Volumen"), g.getFontMetrics().stringWidth("Letra")) + 10;
        int pista = 86;
        int valor = g.getFontMetrics().stringWidth("100%") + 8;
        int renglon = 17;
        int y0 = (ALTO - renglon * 2) / 2;
        float letra = (host.fuente() - LETRA_MIN) / (float) (LETRA_MAX - LETRA_MIN);
        float volumen = codice.sala.Reproductor.unico().volumen();
        letraRect = deslizadorH(g, x, y0, etiqueta, pista, "Letra", letra, host.fuente() + " px",
                neon(p.funcion()), dibujar);
        volumenRect = deslizadorH(g, x, y0 + renglon, etiqueta, pista, "Volumen", volumen,
                Math.round(volumen * 100) + "%", neon(p.clave2()), dibujar);
        return x + etiqueta + pista + valor;
    }

    private Rectangle deslizadorH(Graphics2D g, int x, int y, int etiqueta, int pista, String nombre, float valor,
            String texto, Color color, boolean dibujar) {
        int cy = y + 8;
        int px = x + etiqueta;
        float v = Math.max(0f, Math.min(1f, valor));
        if (dibujar) {
            int base = cy + g.getFontMetrics().getAscent() / 2 - 1;
            g.setColor(TemaInterfaz.TENUE);
            g.drawString(nombre, x, base);
            g.setColor(TemaInterfaz.LINEA);
            g.fill(new RoundRectangle2D.Double(px, cy - 1.5, pista, 3, 3, 3));
            g.setColor(color);
            g.fill(new RoundRectangle2D.Double(px, cy - 1.5, pista * v, 3, 3, 3));
            g.fill(new Ellipse2D.Double(px + pista * v - 5, cy - 5, 10, 10));
            g.setColor(TemaInterfaz.TEXTO);
            g.drawString(texto, px + pista + 8, base);
        }
        return new Rectangle(px - 6, cy - 8, pista + 12, 16);
    }

    /** La palanca de tema, con su nombre debajo. */
    private int mandos(Graphics2D g, Paleta p, int x, boolean dibujar) {
        return palanca(g, p, x, dibujar);
    }

    private int palanca(Graphics2D g, Paleta p, int x, boolean dibujar) {
        int ancho = 44;
        int cx = x + ancho / 2 + 3;
        int base = ALTO - MARGEN - 17;
        if (dibujar) {
            // Lucecita: parpadea 5 segundos después de cambiar de tema.
            long ahora = System.currentTimeMillis();
            boolean encendida = ahora < parpadeoHasta && (ahora / 250) % 2 == 0;
            Color luz = neon(p.cadena());
            g.setColor(encendida ? luz : mezclar(TemaInterfaz.FONDO, luz, apagado() + 0.06f));
            g.fill(new Ellipse2D.Double(x, MARGEN + 7, 6, 6));
            g.setColor(TemaInterfaz.LINEA);
            g.fill(new RoundRectangle2D.Double(cx - 10, base - 2, 20, 5, 5, 5));
            double angulo = Math.toRadians(palanca * 35);
            double largo = 14;
            double tx = cx + Math.sin(angulo) * largo;
            double ty = base - Math.cos(angulo) * largo;
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(mezclar(TemaInterfaz.FONDO, TemaInterfaz.TEXTO, 0.35f));
            g.draw(new java.awt.geom.Line2D.Double(cx, base, tx, ty));
            g.setStroke(new BasicStroke(1f));
            double r = 8;
            Color neon = new Color(0xFF2D55);
            g.setColor(new Color(neon.getRed(), neon.getGreen(), neon.getBlue(), 55));
            g.fill(new Ellipse2D.Double(tx - r - 3, ty - r - 3, (r + 3) * 2, (r + 3) * 2));
            g.setColor(neon);
            g.fill(new Ellipse2D.Double(tx - r, ty - r, r * 2, r * 2));
            nombre(g, "Tema", cx, ALTO - MARGEN - 4);
        }
        palancaRect = new Rectangle(x, MARGEN, ancho, ALTO - MARGEN * 2);
        return x + ancho;
    }

    private void nombre(Graphics2D g, String texto, int cx, int base) {
        Font antes = g.getFont();
        g.setFont(antes.deriveFont(10f));
        g.setColor(TemaInterfaz.TENUE);
        g.drawString(texto, cx - g.getFontMetrics().stringWidth(texto) / 2, base);
        g.setFont(antes);
    }

    /** Cuánto se ve lo apagado: en los temas claros hace falta más para que no desaparezca. */
    private static float apagado() {
        return Paleta.actual().claro() ? 0.34f : 0.16f;
    }

    /** El color del tema llevado a luz de neón: más saturado y brillante. */
    private static Color neon(Color c) {
        float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
        float sat = Math.min(1f, hsb[1] * 1.3f + 0.25f);
        float luz = Paleta.actual().claro() ? 0.92f : 1f;
        return Color.getHSBColor(hsb[0], sat, luz);
    }

    /** El color del tema suavizado hacia el blanco: en los temas oscuros queda pastel. */
    private static Color pastel(Color c) {
        return mezclar(c, Color.WHITE, Paleta.actual().claro() ? 0.3f : 0.32f);
    }

    private static Path2D hexagono(double cx, double cy, double r) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i - 30);
            double px = cx + Math.cos(a) * r;
            double py = cy + Math.sin(a) * r;
            if (i == 0) {
                p.moveTo(px, py);
            } else {
                p.lineTo(px, py);
            }
        }
        p.closePath();
        return p;
    }

    private static Color mezclar(Color a, Color b, float t) {
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
