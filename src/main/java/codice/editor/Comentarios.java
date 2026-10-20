package codice.editor;

/** Pone o quita el comentario de una línea, respetando la sangría. */
public final class Comentarios {
    private Comentarios() {
    }

    public static String alternarLinea(String linea, String prefijo, String sufijo) {
        if (prefijo == null || prefijo.isEmpty() || linea == null) {
            return linea;
        }
        int i = 0;
        while (i < linea.length()) {
            char c = linea.charAt(i);
            if (c != ' ' && c != '\t') {
                break;
            }
            i++;
        }
        String sangria = linea.substring(0, i);
        String cuerpo = linea.substring(i);
        String conEspacio = prefijo + " ";
        if (cuerpo.startsWith(conEspacio) || cuerpo.startsWith(prefijo)) {
            String resto = cuerpo.startsWith(conEspacio)
                    ? cuerpo.substring(conEspacio.length())
                    : cuerpo.substring(prefijo.length());
            if (sufijo != null && !sufijo.isEmpty()) {
                String terminacion = " " + sufijo;
                if (resto.endsWith(terminacion)) {
                    resto = resto.substring(0, resto.length() - terminacion.length());
                } else if (resto.endsWith(sufijo)) {
                    resto = resto.substring(0, resto.length() - sufijo.length());
                }
            }
            return sangria + resto;
        }
        if (sufijo == null || sufijo.isEmpty()) {
            return sangria + conEspacio + cuerpo;
        }
        return sangria + conEspacio + cuerpo + " " + sufijo;
    }
}
