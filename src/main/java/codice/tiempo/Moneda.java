package codice.tiempo;

/**
 * La moneda en que se cobra. Los montos se guardan en unidades enteras (pesos, dólares, euros) y se escriben
 * con punto de miles, como se lee en español: «$ 59.600», «US$ 1.250», «1.250 €».
 */
public enum Moneda {
    CLP("Peso chileno", "$ ", "", 15.25, "Boleta de honorarios",
            "La retención de la boleta cambia cada año: confirma la tasa vigente en sii.cl."),
    USD("Dólar estadounidense", "US$ ", "", 0, "Retención de impuestos",
            "Si te retienen impuestos al pagarte, escribe el porcentaje. Revisa la tasa que aplica en tu país."),
    EUR("Euro", "", " €", 0, "Retención de impuestos",
            "En España, por ejemplo, el IRPF de autónomos suele retenerse en la factura. Revisa la tasa de tu país.");

    public final String nombre;
    private final String antes;
    private final String despues;
    /** Retención sugerida al elegir la moneda (la persona la puede cambiar). */
    public final double retencionSugerida;
    public final String tituloRetencion;
    public final String avisoRetencion;

    Moneda(String nombre, String antes, String despues, double retencionSugerida, String tituloRetencion,
           String avisoRetencion) {
        this.nombre = nombre;
        this.antes = antes;
        this.despues = despues;
        this.retencionSugerida = retencionSugerida;
        this.tituloRetencion = tituloRetencion;
        this.avisoRetencion = avisoRetencion;
    }

    public String codigo() {
        return name();
    }

    /** «$ 59.600» · «US$ 1.250» · «1.250 €» · «-$ 3.000». */
    public String escribir(long monto) {
        String digitos = Long.toString(Math.abs(monto));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digitos.length(); i++) {
            if (i > 0 && (digitos.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digitos.charAt(i));
        }
        return (monto < 0 ? "-" : "") + antes + sb + despues;
    }

    /** La moneda guardada; si no se reconoce, CLP (la de siempre). */
    public static Moneda de(Object codigo) {
        if (codigo != null) {
            for (Moneda m : values()) {
                if (m.name().equalsIgnoreCase(String.valueOf(codigo).strip())) {
                    return m;
                }
            }
        }
        return CLP;
    }

    @Override
    public String toString() {
        return name() + " · " + nombre;
    }
}
