package codice.sala;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/** Compone y suena un instrumental suave. Las notas salen de aquí: no hay pistas ajenas. */
public final class Motor {
    public enum Pieza {
        BRASA("Brasa", 76, new int[] {0, 5, 3, 7}),
        LLUVIA("Lluvia", 84, new int[] {0, 7, 5, 3}),
        TALLER("Taller", 70, new int[] {2, 7, 9, 0}),
        NOCHE("Noche", 64, new int[] {0, 3, 5, 10}),
        PAPEL("Papel", 92, new int[] {0, 5, 7, 3});

        public final String nombre;
        public final int pulso;
        final int[] bajos;

        Pieza(String nombre, int pulso, int[] bajos) {
            this.nombre = nombre;
            this.pulso = pulso;
            this.bajos = bajos;
        }
    }

    private static final int FRECUENCIA = 44100;
    private static Motor unico;

    private final Object cierre = new Object();
    private volatile boolean sonar;
    private volatile float volumen = 0.42f;
    private volatile Pieza pieza = Pieza.BRASA;
    private volatile int paso;
    private Thread hilo;
    private SourceDataLine linea;

    public static Motor unico() {
        if (unico == null) {
            unico = new Motor();
        }
        return unico;
    }

    public boolean sonando() {
        return sonar;
    }

    public Pieza pieza() {
        return pieza;
    }

    public int paso() {
        return paso;
    }

    public void pieza(Pieza nueva) {
        if (nueva != null) {
            pieza = nueva;
        }
    }

    public float volumen() {
        return volumen;
    }

    public void volumen(float valor) {
        volumen = Math.max(0f, Math.min(1f, valor));
    }

    public void escuchar() throws LineUnavailableException {
        synchronized (cierre) {
            if (sonar) {
                return;
            }
            AudioFormat formato = new AudioFormat(FRECUENCIA, 16, 2, true, false);
            linea = AudioSystem.getSourceDataLine(formato);
            linea.open(formato, FRECUENCIA / 4);
            linea.start();
            sonar = true;
            hilo = new Thread(this::bucle, "codice-sala");
            hilo.setDaemon(true);
            hilo.start();
        }
    }

    public void pausar() {
        sonar = false;
        Thread actual = hilo;
        if (actual != null) {
            try {
                actual.join(400);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (cierre) {
            if (linea != null) {
                linea.stop();
                linea.close();
                linea = null;
            }
        }
    }

    /** Una muestra estéreo en -1..1. Sirve para probar la pieza sin abrir el audio. */
    public static float[] tono(Pieza pieza, long n) {
        double pulso = FRECUENCIA * 60.0 / pieza.pulso;
        double dieciseis = pulso / 4.0;
        long indice = (long) (n / dieciseis);
        int enCompas = (int) (indice % 16);
        int acorde = pieza.bajos[(int) ((indice / 16) % pieza.bajos.length)];
        double dentro = (n - indice * dieciseis) / FRECUENCIA;
        double golpe = 0;
        if (enCompas == 0 || enCompas == 8 || enCompas == 10) {
            double f = 70 + 90 * Math.exp(-dentro * 28);
            golpe = Math.sin(2 * Math.PI * f * dentro) * Math.exp(-dentro * (enCompas == 10 ? 16 : 8));
            if (enCompas == 10) {
                golpe *= 0.45;
            }
        }
        double charles = 0;
        if (enCompas % 2 == 1 || enCompas == 4 || enCompas == 12) {
            double ruido = hash(n) * Math.exp(-dentro * (enCompas % 2 == 1 ? 40 : 18));
            charles = ruido * 0.35;
        }
        int raiz = 45 + acorde;
        double bajo = Math.sin(2 * Math.PI * hercios(raiz) * n / FRECUENCIA);
        double envolventeBajo = enCompas == 0 || enCompas == 6 ? Math.exp(-dentro * 3.2) : 0.15;
        bajo *= 0.55 * envolventeBajo;
        double tecla = 0.22 * Math.sin(2 * Math.PI * hercios(raiz + 24) * n / FRECUENCIA)
                + 0.16 * Math.sin(2 * Math.PI * hercios(raiz + 27) * n / FRECUENCIA)
                + 0.14 * Math.sin(2 * Math.PI * hercios(raiz + 31) * n / FRECUENCIA);
        tecla *= 0.55 + 0.45 * Math.sin(2 * Math.PI * n / (FRECUENCIA * 6.5));
        double izquierda = golpe * 0.72 + charles * 0.22 + bajo + tecla * 0.8;
        double derecha = golpe * 0.66 + charles * 0.18 + bajo * 0.92 + tecla;
        return new float[] {limitar(izquierda), limitar(derecha)};
    }

    private void bucle() {
        byte[] buffer = new byte[2048];
        long n = 0;
        double suave = 0;
        while (sonar) {
            Pieza actual = pieza;
            float vol = volumen;
            for (int i = 0; i < buffer.length; i += 4) {
                float[] par = tono(actual, n);
                suave += (par[1] - suave) * 0.35;
                par[1] = (float) (par[1] * 0.7 + suave * 0.3);
                escribir(buffer, i, par[0] * vol);
                escribir(buffer, i + 2, par[1] * vol);
                double dieciseis = FRECUENCIA * 60.0 / actual.pulso / 4.0;
                paso = (int) ((n / dieciseis) % 16);
                n++;
            }
            SourceDataLine destino = linea;
            if (!sonar || destino == null) {
                break;
            }
            destino.write(buffer, 0, buffer.length);
        }
    }

    private static void escribir(byte[] buffer, int i, float muestra) {
        short valor = (short) (limitar(muestra) * 32767);
        buffer[i] = (byte) valor;
        buffer[i + 1] = (byte) (valor >> 8);
    }

    private static float limitar(double valor) {
        if (valor > 1) {
            return 1f;
        }
        if (valor < -1) {
            return -1f;
        }
        return (float) valor;
    }

    private static double hercios(int midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    private static double hash(long n) {
        long x = n * 1103515245L + 12345L;
        int entero = (int) ((x >> 16) & 0xFFFF);
        return entero / 32768.0 - 1.0;
    }
}
