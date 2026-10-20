package codice.tiempo;

import java.time.Duration;

/** Plata y horas: lo que vale el tiempo en pesos chilenos, lo que realmente se gana por hora y la boleta. */
public final class Finanzas {
    private Finanzas() {
    }

    /** «$ 12.500»; con signo si es negativo. */
    /** Un monto en la moneda elegida: «$ 59.600», «US$ 1.250», «1.250 €». */
    public static String dinero(long monto, Moneda moneda) {
        return (moneda == null ? Moneda.CLP : moneda).escribir(monto);
    }

    public static String clp(long pesos) {
        String digitos = Long.toString(Math.abs(pesos));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digitos.length(); i++) {
            if (i > 0 && (digitos.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digitos.charAt(i));
        }
        return (pesos < 0 ? "-$ " : "$ ") + sb;
    }

    /** Lo que valen esas horas con esa tarifa por hora, al peso más cercano. */
    public static long valor(Duration trabajado, long tarifaHora) {
        return Math.round(trabajado.toSeconds() / 3600.0 * tarifaHora);
    }

    /** Lo que de verdad ganó por hora quien cobró un precio cerrado; 0 si aún no hay horas. */
    public static long gananciaPorHora(long precio, Duration trabajado) {
        if (trabajado.toSeconds() < 60) {
            return 0;
        }
        return Math.round(precio / (trabajado.toSeconds() / 3600.0));
    }

    /** «2 h 05 min», «45 min», «0 min». */
    public static String horas(Duration d) {
        long minutos = Math.max(0, Math.round(d.toSeconds() / 60.0));
        long h = minutos / 60;
        long m = minutos % 60;
        return h == 0 ? m + " min" : h + " h " + String.format("%02d", m) + " min";
    }

    /** «25:00», «04:07». */
    public static String reloj(Duration d) {
        long s = Math.max(0, d.toSeconds());
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    /** La boleta de honorarios: lo que se emite, lo que se retiene y lo que llega al bolsillo. */
    public record Boleta(long bruto, long retencion, long liquido, double tasa) {
    }

    /** {@code tasa} en porcentaje (por ejemplo 15,25). Cambia cada año: se confirma en el SII. */
    public static Boleta deBruto(long bruto, double tasa) {
        long retencion = Math.round(bruto * tasa / 100.0);
        return new Boleta(bruto, retencion, bruto - retencion, tasa);
    }

    /** Cuánto emitir para que, descontada la retención, queden esos pesos líquidos. */
    public static Boleta deLiquido(long liquido, double tasa) {
        if (tasa >= 100) {
            throw new IllegalArgumentException("La retención debe ser menor a 100 %");
        }
        long bruto = Math.round(liquido / (1 - tasa / 100.0));
        return deBruto(bruto, tasa);
    }
}
