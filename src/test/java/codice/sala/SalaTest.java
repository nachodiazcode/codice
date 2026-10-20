package codice.sala;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SalaTest {
    @Test
    void laInstrumentalDuraUnosDosMinutosYNoSatura() {
        float[] cancion = Instrumental.componer();
        double segundos = cancion.length / 2.0 / Instrumental.FRECUENCIA;
        assertEquals(Instrumental.duracion(), segundos, 0.01);
        assertTrue(segundos > 110 && segundos < 130, "dura " + segundos);
        float pico = 0;
        for (float m : cancion) {
            pico = Math.max(pico, Math.abs(m));
        }
        assertTrue(pico > 0.5 && pico < 1.0, "pico " + pico);
        // Empieza en silencio (fundido) y la intro es más suave que el groove.
        assertEquals(0f, cancion[0], 0.001f);
        assertTrue(rms(cancion, 2, 8) < rms(cancion, 20, 30) * 0.6, "la intro debe ser más suave");
        // Es la misma canción cada vez.
        assertEquals(cancion[123456], Instrumental.componer()[123456], 0f);
    }

    @Test
    void lasSeccionesSiguenLaForma() {
        assertEquals(Instrumental.Seccion.INTRO, Instrumental.seccion(0));
        assertEquals(Instrumental.Seccion.A, Instrumental.seccion(4));
        assertEquals(Instrumental.Seccion.B, Instrumental.seccion(12));
        assertEquals(Instrumental.Seccion.QUIEBRE, Instrumental.seccion(20));
        assertEquals(Instrumental.Seccion.A2, Instrumental.seccion(24));
        assertEquals(Instrumental.Seccion.CIERRE, Instrumental.seccion(Instrumental.COMPASES - 1));
        assertEquals(440.0, Instrumental.hercios(69), 1e-9);
    }

    @Test
    void laListaTraeLaDeCodiceYTusCanciones(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("Lluvia en Valparaíso.mp3"), "x");
        Files.writeString(dir.resolve("demo_suno.wav"), "x");
        Files.writeString(dir.resolve("notas.txt"), "no es música");
        List<Reproductor.Pista> lista = Reproductor.buscar(dir);
        assertEquals(3, lista.size());
        assertFalse(lista.get(0).propia());
        assertEquals(Instrumental.TITULO, lista.get(0).titulo());
        assertEquals("Lluvia en Valparaíso", lista.get(1).titulo());
        assertEquals("demo suno", lista.get(2).titulo());
        assertEquals(1, Reproductor.buscar(dir.resolve("no-existe")).size());
    }

    @Test
    void elVolumenSeAplicaYMideElNivel() {
        float[] uno = {0.5f, -0.5f, 0.5f, -0.5f};
        byte[] pcm = Instrumental.aPcm(uno);
        byte[] salida = new byte[pcm.length];
        float nivelLleno = Reproductor.copiarConVolumen(pcm, 0, salida, pcm.length, 1f);
        short primera = (short) ((salida[0] & 0xFF) | (salida[1] << 8));
        assertEquals(16384, primera, 2);
        float nivelBajo = Reproductor.copiarConVolumen(pcm, 0, salida, pcm.length, 0.5f);
        assertTrue(nivelBajo < nivelLleno);
        assertEquals(0f, Reproductor.copiarConVolumen(pcm, 0, salida, pcm.length, 0f));
    }

    @Test
    void conviertePasandoPorAfconvertEnMac(@TempDir Path dir) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isExecutable(Path.of("/usr/bin/afconvert")));
        Path wav = dir.resolve("corta.wav");
        float[] corta = new float[Instrumental.FRECUENCIA];
        for (int i = 0; i < corta.length; i++) {
            corta[i] = (float) Math.sin(i * 0.05) * 0.3f;
        }
        Instrumental.escribirWav(corta, wav);
        Path m4a = dir.resolve("corta.m4a");
        Process p = new ProcessBuilder("/usr/bin/afconvert", "-f", "m4af", "-d", "aac", wav.toString(), m4a.toString())
                .start();
        assertEquals(0, p.waitFor());
        String antes = System.getProperty("user.home");
        System.setProperty("user.home", dir.toString());
        try {
            Path convertido = Reproductor.convertir(m4a);
            assertTrue(Files.size(convertido) > 1000);
            assertTrue(convertido.toString().contains(".convertidas"));
            assertEquals(convertido, Reproductor.convertir(m4a), "la segunda vez usa la ya convertida");
        } finally {
            System.setProperty("user.home", antes);
        }
    }

    private static double rms(float[] estereo, double desde, double hasta) {
        int a = (int) (desde * Instrumental.FRECUENCIA) * 2;
        int b = (int) (hasta * Instrumental.FRECUENCIA) * 2;
        double suma = 0;
        for (int i = a; i < b; i++) {
            suma += estereo[i] * estereo[i];
        }
        return Math.sqrt(suma / (b - a));
    }
}
