package codice.ui;

import java.awt.Toolkit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Una campanita corta y suave para cuando termina un foco o una pausa. Sin archivos de audio. */
final class Tono {
    private Tono() {
    }

    static void campana(boolean paraFoco) {
        Thread hilo = new Thread(() -> {
            try {
                AudioFormat formato = new AudioFormat(44_100, 16, 1, true, false);
                byte[] datos = paraFoco ? notas(880, 1320) : notas(1320, 880);
                try (SourceDataLine linea = AudioSystem.getSourceDataLine(formato)) {
                    linea.open(formato);
                    linea.start();
                    linea.write(datos, 0, datos.length);
                    linea.drain();
                }
            } catch (Exception | LinkageError e) {
                Toolkit.getDefaultToolkit().beep();
            }
        }, "campana");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** Dos notas de 0,22 s con un golpe y una caída suave. */
    static byte[] notas(double primera, double segunda) {
        int muestras = (int) (44_100 * 0.22);
        byte[] salida = new byte[muestras * 2 * 2];
        double[] frecuencias = {primera, segunda};
        for (int n = 0; n < 2; n++) {
            for (int i = 0; i < muestras; i++) {
                double t = i / 44_100.0;
                double envolvente = Math.min(1, i / 400.0) * Math.exp(-t * 9);
                double onda = Math.sin(2 * Math.PI * frecuencias[n] * t) * 0.8
                        + Math.sin(2 * Math.PI * frecuencias[n] * 2 * t) * 0.2;
                short valor = (short) (onda * envolvente * 0.35 * Short.MAX_VALUE);
                int k = (n * muestras + i) * 2;
                salida[k] = (byte) (valor & 0xFF);
                salida[k + 1] = (byte) ((valor >> 8) & 0xFF);
            }
        }
        return salida;
    }
}
