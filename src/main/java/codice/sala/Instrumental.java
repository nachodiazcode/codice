package codice.sala;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * «Noches de código»: un lo-fi de unos dos minutos compuesto y sintetizado por Códice (sin copyright).
 * Piano eléctrico, bajo redondo, batería con swing, una melodía con eco y el ruido de un vinilo. Se arma
 * entero en memoria, así que suena igual en cualquier equipo y no ocupa espacio en el instalador.
 *
 * <p>Forma: intro · A · B (con melodía) · quiebre · A' (con melodía) · cierre.
 */
public final class Instrumental {
    private Instrumental() {
    }

    public static final int FRECUENCIA = 44100;
    public static final String TITULO = "Noches de código";
    static final double BPM = 84;
    static final double SWING = 0.08;

    /** Secciones en compases: intro 4 · A 8 · B 8 · quiebre 4 · A' 12 · cierre 4. */
    private static final int INTRO = 4;
    private static final int A = 8;
    private static final int B = 8;
    private static final int QUIEBRE = 4;
    private static final int A2 = 12;
    private static final int CIERRE = 4;
    static final int COMPASES = INTRO + A + B + QUIEBRE + A2 + CIERRE;

    // Acordes: [bajo, voces...] en MIDI. A: Gm9 C9 Fmaj9 Dm9 · B: Bbmaj7 Am7 Gm9 C7sus4.
    private static final int[][] ACORDES_A = {
        {43, 58, 62, 65, 69}, {48, 52, 58, 62, 67}, {41, 57, 60, 64, 67}, {38, 53, 57, 60, 64}};
    private static final int[][] ACORDES_B = {
        {46, 57, 62, 65, 69}, {45, 55, 60, 64, 67}, {43, 58, 62, 65, 69}, {48, 58, 65, 67, 70}};

    // Melodía en la sección B y en A': {compás, pulso, duración en pulsos, nota}.
    private static final double[][] MELODIA = {
        {0, 0.5, 1, 74}, {0, 1.5, 0.5, 72}, {0, 2, 1.5, 69},
        {1, 0.5, 0.5, 72}, {1, 1, 1, 74}, {1, 2.5, 1.5, 72},
        {2, 0, 1, 70}, {2, 1, 0.5, 69}, {2, 1.5, 1, 67}, {2, 3, 1, 65},
        {3, 0.5, 2.5, 67}, {3, 3.5, 0.5, 70}};
    private static final double[][] RESPUESTA = {
        {0, 0, 1.5, 77}, {0, 2, 1, 76}, {0, 3, 1, 74},
        {1, 0.5, 1, 72}, {1, 1.5, 1.5, 74},
        {2, 0, 0.5, 70}, {2, 0.5, 0.5, 69}, {2, 1, 1.5, 67}, {2, 3, 1, 69},
        {3, 0.5, 2, 65}, {3, 3, 1, 64}};

    private static double segundosPorPulso() {
        return 60.0 / BPM;
    }

    /** Duración total en segundos (incluye la cola del último acorde). */
    public static double duracion() {
        return COMPASES * 4 * segundosPorPulso() + 5.0;
    }

    /** La canción completa, estéreo intercalado (izquierda, derecha, …) en -1..1. */
    public static float[] componer() {
        int cuadros = (int) (duracion() * FRECUENCIA);
        float[] izq = new float[cuadros];
        float[] der = new float[cuadros];
        float[] ecoIzq = new float[cuadros];
        float[] ecoDer = new float[cuadros];
        Random azar = new Random(84);

        for (int compas = 0; compas < COMPASES; compas++) {
            Seccion s = seccion(compas);
            int[][] progresion = s == Seccion.B ? ACORDES_B : ACORDES_A;
            int[] acorde = progresion[compas % 4];
            double inicio = compas * 4 * segundosPorPulso();

            // Piano eléctrico: el acorde en el 1 y la anticipación en el «y» del 2.
            double fuerza = s == Seccion.INTRO || s == Seccion.CIERRE ? 0.75 : 1.0;
            boolean ultimo = compas == COMPASES - 1;
            acorde(izq, der, acorde, inicio, ultimo ? 6.5 : 1.9, 0.20 * fuerza, azar);
            if (!ultimo) {
                acorde(izq, der, acorde, inicio + 2.5 * segundosPorPulso(), 1.4, 0.13 * fuerza, azar);
            }

            // Bajo.
            if (s != Seccion.INTRO && s != Seccion.CIERRE) {
                bajo(izq, der, acorde[0], inicio, 1.6, 0.42);
                bajo(izq, der, acorde[0] + 7, inicio + 2.5 * segundosPorPulso(), 0.5, 0.30);
                bajo(izq, der, acorde[0], inicio + 3 * segundosPorPulso(), 0.8, 0.32);
            } else if (ultimo) {
                bajo(izq, der, acorde[0], inicio, 5.5, 0.35);
            }

            // Batería.
            if (s == Seccion.A || s == Seccion.B || s == Seccion.A2) {
                bateria(izq, der, inicio, compas, azar, true);
            } else if (s == Seccion.QUIEBRE) {
                bateria(izq, der, inicio, compas, azar, false);
            }

            // Melodía con eco en B y en A'.
            double[][] frase = null;
            int enFrase = 0;
            if (s == Seccion.B) {
                frase = (compas - INTRO - A) < 4 ? MELODIA : RESPUESTA;
                enFrase = (compas - INTRO - A) % 4;
            } else if (s == Seccion.A2 && compas - INTRO - A - B - QUIEBRE >= 4) {
                int dentro = compas - INTRO - A - B - QUIEBRE - 4;
                frase = dentro < 4 ? RESPUESTA : MELODIA;
                enFrase = dentro % 4;
            }
            if (frase != null) {
                for (double[] nota : frase) {
                    if ((int) nota[0] == enFrase) {
                        double t = inicio + nota[1] * segundosPorPulso();
                        melodia(izq, der, ecoIzq, ecoDer, (int) nota[3], t, nota[2] * segundosPorPulso(), 0.16);
                    }
                }
            }
        }
        // Eco de la melodía: 3/8 de pulso de distancia, cruzado entre canales.
        int retardo = (int) (0.75 * segundosPorPulso() * FRECUENCIA);
        for (int i = retardo; i < cuadros; i++) {
            ecoIzq[i] += ecoDer[i - retardo] * 0.42f;
            ecoDer[i] += ecoIzq[i - retardo] * 0.42f;
        }
        for (int i = 0; i < cuadros; i++) {
            izq[i] += ecoIzq[i] * 0.55f;
            der[i] += ecoDer[i] * 0.55f;
        }
        vinilo(izq, der, azar);
        return masterizar(izq, der);
    }

    enum Seccion { INTRO, A, B, QUIEBRE, A2, CIERRE }

    static Seccion seccion(int compas) {
        if (compas < INTRO) {
            return Seccion.INTRO;
        }
        if (compas < INTRO + A) {
            return Seccion.A;
        }
        if (compas < INTRO + A + B) {
            return Seccion.B;
        }
        if (compas < INTRO + A + B + QUIEBRE) {
            return Seccion.QUIEBRE;
        }
        if (compas < INTRO + A + B + QUIEBRE + A2) {
            return Seccion.A2;
        }
        return Seccion.CIERRE;
    }

    // ---------------------------------------------------------------- instrumentos

    /** Piano eléctrico tipo Rhodes: fundamental, segundo armónico y una campanita que se apaga rápido. */
    private static void acorde(float[] izq, float[] der, int[] notas, double inicio, double dura, double volumen,
                               Random azar) {
        for (int v = 1; v < notas.length; v++) {
            double rasgueo = (v - 1) * 0.012 + azar.nextDouble() * 0.006;
            double pan = -0.35 + 0.7 * (v - 1) / (notas.length - 2.0);
            double vel = volumen * (0.85 + azar.nextDouble() * 0.25);
            tecla(izq, der, hercios(notas[v]), inicio + rasgueo, dura, vel, pan);
        }
    }

    private static void tecla(float[] izq, float[] der, double f, double inicio, double dura, double vol, double pan) {
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) ((dura + 0.9) * FRECUENCIA);
        double gi = vol * Math.sqrt(0.5 * (1 - pan));
        double gd = vol * Math.sqrt(0.5 * (1 + pan));
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double ataque = Math.min(1, t / 0.004);
            double cuerpo = Math.exp(-t * 1.15);
            double suelta = t > dura ? Math.exp(-(t - dura) * 7) : 1;
            double campana = Math.sin(2 * Math.PI * f * 4.07 * t) * Math.exp(-t * 14) * 0.35;
            double tremolo = 1 + 0.12 * Math.sin(2 * Math.PI * 4.6 * t);
            double onda = Math.sin(2 * Math.PI * f * t) + 0.28 * Math.sin(2 * Math.PI * f * 2 * t) * Math.exp(-t * 2.2)
                    + campana;
            double s = onda * ataque * cuerpo * suelta * tremolo;
            izq[desde + k] += (float) (s * gi);
            der[desde + k] += (float) (s * gd * (1 + 0.04 * Math.sin(2 * Math.PI * 0.3 * t)));
        }
    }

    private static void bajo(float[] izq, float[] der, int midi, double inicio, double dura, double vol) {
        double f = hercios(midi);
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) ((dura + 0.25) * FRECUENCIA);
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double env = Math.min(1, t / 0.01) * (t > dura ? Math.exp(-(t - dura) * 18) : Math.exp(-t * 0.6));
            double s = (Math.sin(2 * Math.PI * f * t) + 0.18 * Math.sin(2 * Math.PI * f * 2 * t)) * env * vol;
            izq[desde + k] += (float) s;
            der[desde + k] += (float) s;
        }
    }

    /** Bombo, caja con escobilla y platillos con swing. {@code completa} false = solo un pulso suave. */
    private static void bateria(float[] izq, float[] der, double inicio, int compas, Random azar, boolean completa) {
        double p = segundosPorPulso();
        bombo(izq, der, inicio, 0.85);
        if (completa) {
            bombo(izq, der, inicio + 1.75 * p, 0.55);
            bombo(izq, der, inicio + 2.5 * p, 0.75);
            caja(izq, der, inicio + p, 0.38, azar);
            caja(izq, der, inicio + 3 * p, 0.42, azar);
            for (int corchea = 0; corchea < 8; corchea++) {
                double t = inicio + corchea * 0.5 * p + (corchea % 2 == 1 ? SWING * p : 0);
                boolean abierto = corchea == 7 && compas % 4 == 3;
                platillo(izq, der, t, (corchea % 2 == 0 ? 0.16 : 0.10) * (0.8 + azar.nextDouble() * 0.4), abierto, azar);
            }
        } else {
            bombo(izq, der, inicio + 2 * p, 0.45);
        }
    }

    private static void bombo(float[] izq, float[] der, double inicio, double vol) {
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) (0.45 * FRECUENCIA);
        double fase = 0;
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double f = 48 + 90 * Math.exp(-t * 30);
            fase += 2 * Math.PI * f / FRECUENCIA;
            double s = Math.sin(fase) * Math.exp(-t * 7.5) * vol;
            izq[desde + k] += (float) s;
            der[desde + k] += (float) s;
        }
    }

    private static void caja(float[] izq, float[] der, double inicio, double vol, Random azar) {
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) (0.28 * FRECUENCIA);
        double previo = 0;
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double ruido = azar.nextDouble() * 2 - 1;
            double paso = ruido - previo * 0.6;
            previo = ruido;
            double s = (paso * 0.7 * Math.exp(-t * 16) + Math.sin(2 * Math.PI * 185 * t) * Math.exp(-t * 28) * 0.5) * vol;
            izq[desde + k] += (float) (s * 0.9);
            der[desde + k] += (float) s;
        }
    }

    private static void platillo(float[] izq, float[] der, double inicio, double vol, boolean abierto, Random azar) {
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) ((abierto ? 0.35 : 0.07) * FRECUENCIA);
        double previo = 0;
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double ruido = azar.nextDouble() * 2 - 1;
            double agudo = ruido - previo;
            previo = ruido;
            double s = agudo * Math.exp(-t * (abierto ? 9 : 55)) * vol;
            izq[desde + k] += (float) (s * 0.8);
            der[desde + k] += (float) (s * 1.1);
        }
    }

    /** Una flauta suave con vibrato; también alimenta el eco. */
    private static void melodia(float[] izq, float[] der, float[] ecoIzq, float[] ecoDer, int midi, double inicio,
                                double dura, double vol) {
        double f = hercios(midi);
        int desde = (int) (inicio * FRECUENCIA);
        int largo = (int) ((dura + 0.35) * FRECUENCIA);
        double fase = 0;
        for (int k = 0; k < largo && desde + k < izq.length; k++) {
            double t = k / (double) FRECUENCIA;
            double vibrato = t > 0.18 ? 0.006 * Math.sin(2 * Math.PI * 5.2 * t) : 0;
            fase += 2 * Math.PI * f * (1 + vibrato) / FRECUENCIA;
            double env = Math.min(1, t / 0.035) * (t > dura ? Math.exp(-(t - dura) * 10) : 1 - 0.15 * Math.min(1, t));
            double s = (Math.sin(fase) + 0.12 * Math.sin(3 * fase) + 0.05 * Math.sin(2 * fase)) * env * vol;
            izq[desde + k] += (float) (s * 0.95);
            der[desde + k] += (float) (s * 0.85);
            ecoIzq[desde + k] += (float) (s * 0.5);
        }
    }

    /** Siseo suave y crujidos de vinilo, más presentes al principio y al final. */
    private static void vinilo(float[] izq, float[] der, Random azar) {
        double siseo = 0;
        int fin = izq.length;
        int finIntro = (int) (INTRO * 4 * segundosPorPulso() * FRECUENCIA);
        int inicioCierre = (int) ((COMPASES - CIERRE) * 4 * segundosPorPulso() * FRECUENCIA);
        for (int i = 0; i < fin; i++) {
            double ruido = azar.nextDouble() * 2 - 1;
            siseo += (ruido - siseo) * 0.05;
            double presencia = i < finIntro || i > inicioCierre ? 1.0 : 0.45;
            double s = siseo * 0.018 * presencia;
            if (azar.nextInt(9000) == 0) {
                s += (azar.nextDouble() - 0.5) * 0.25 * presencia;
            }
            izq[i] += (float) s;
            der[i] += (float) s;
        }
    }

    /** Filtro cálido que se abre en la intro y se cierra en el quiebre y el final; nivel y saturación suave. */
    private static float[] masterizar(float[] izq, float[] der) {
        int n = izq.length;
        double compasSeg = 4 * segundosPorPulso();
        double li = 0;
        double ld = 0;
        double pico = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) FRECUENCIA;
            double compas = t / compasSeg;
            double corte;
            if (compas < INTRO) {
                corte = 900 + (5200 - 900) * Math.pow(compas / INTRO, 2);
            } else if (seccion((int) compas) == Seccion.QUIEBRE) {
                corte = 2200;
            } else if (compas >= COMPASES - CIERRE) {
                double avance = Math.min(1, (compas - (COMPASES - CIERRE)) / (CIERRE + 2.0));
                corte = 5200 - 4300 * avance;
            } else {
                corte = 6500;
            }
            double a = 1 - Math.exp(-2 * Math.PI * corte / FRECUENCIA);
            li += (izq[i] - li) * a;
            ld += (der[i] - ld) * a;
            izq[i] = (float) li;
            der[i] = (float) ld;
            pico = Math.max(pico, Math.max(Math.abs(li), Math.abs(ld)));
        }
        double ganancia = pico > 0 ? 0.92 / pico * 1.25 : 1;
        int fundido = (int) (3.5 * FRECUENCIA);
        float[] salida = new float[n * 2];
        for (int i = 0; i < n; i++) {
            double desvanecer = i > n - fundido ? (n - i) / (double) fundido : 1;
            double entrada = Math.min(1, i / (0.4 * FRECUENCIA));
            salida[2 * i] = (float) (Math.tanh(izq[i] * ganancia) * 0.94 * desvanecer * entrada);
            salida[2 * i + 1] = (float) (Math.tanh(der[i] * ganancia) * 0.94 * desvanecer * entrada);
        }
        return salida;
    }

    static double hercios(int midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    // ---------------------------------------------------------------- formatos

    /** PCM de 16 bits, estéreo, little-endian: lo que espera la tarjeta de sonido. */
    public static byte[] aPcm(float[] estereo) {
        ByteBuffer b = ByteBuffer.allocate(estereo.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (float m : estereo) {
            b.putShort((short) Math.round(Math.max(-1, Math.min(1, m)) * 32767));
        }
        return b.array();
    }

    /** Guarda un WAV (para la web o para escucharlo en cualquier reproductor). */
    public static void escribirWav(float[] estereo, Path destino) throws IOException {
        byte[] pcm = aPcm(estereo);
        ByteBuffer cabeza = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        cabeza.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
        cabeza.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2).putInt(FRECUENCIA)
                .putInt(FRECUENCIA * 4).putShort((short) 4).putShort((short) 16);
        cabeza.put("data".getBytes()).putInt(pcm.length);
        try (OutputStream salida = Files.newOutputStream(destino)) {
            salida.write(cabeza.array());
            salida.write(pcm);
        }
    }

    /** {@code java -cp … codice.sala.Instrumental salida.wav}: exporta la canción. */
    public static void main(String[] args) throws IOException {
        long t0 = System.currentTimeMillis();
        float[] cancion = componer();
        escribirWav(cancion, Path.of(args.length > 0 ? args[0] : "noches-de-codigo.wav"));
        System.out.printf("%s: %.1f s, compuesta en %d ms%n", TITULO, duracion(), System.currentTimeMillis() - t0);
    }
}
