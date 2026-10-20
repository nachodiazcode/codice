package codice.guias;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Una guía paso a paso. Se escribe en Markdown (ver {@link LectorGuia}) para que cualquiera pueda sumar
 * guías nuevas sin tocar código: las incluidas viven en el jar y las propias en ~/.codice/guias.
 */
public record Guia(String id, String titulo, String para, String nivel, int minutos, String resumen,
                   List<Variable> variables, List<Paso> pasos) {
    public Guia {
        variables = List.copyOf(variables);
        pasos = List.copyOf(pasos);
    }

    /** Un dato que la persona completa una vez (nombre del bucket, región…) y se usa en los comandos. */
    public record Variable(String nombre, String porDefecto, String ayuda) {
    }

    public record Paso(String titulo, List<Bloque> bloques, String verificar) {
        public Paso {
            bloques = List.copyOf(bloques);
            verificar = verificar == null ? "" : verificar.strip();
        }
    }

    /**
     * Un trozo del paso. TEXTO es Markdown sencillo; COMANDO se puede ejecutar en la consola de Códice;
     * TERMINAL es interactivo (pide datos) y solo se copia; ARCHIVO se crea en el proyecto.
     */
    public record Bloque(Tipo tipo, String nombre, String contenido) {
        public enum Tipo { TEXTO, COMANDO, TERMINAL, ARCHIVO }
    }

    private static final Pattern MARCA = Pattern.compile("\\{\\{(\\w+)}}");
    /** Lo que se acepta en un dato que irá a un comando: sin espacios, comillas ni ; | & $ ` */
    private static final Pattern SEGURO = Pattern.compile("[A-Za-z0-9._:/@-]+");

    /** Reemplaza {{nombre}} por el valor; si falta, usa el de ejemplo de la guía. */
    public String completar(String texto, Map<String, String> valores) {
        Matcher m = MARCA.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            String nombre = m.group(1);
            String valor = valores.get(nombre);
            if (valor == null || valor.isBlank()) {
                valor = variables.stream().filter(v -> v.nombre().equals(nombre)).map(Variable::porDefecto)
                        .findFirst().orElse(m.group());
            }
            m.appendReplacement(salida, Matcher.quoteReplacement(valor.strip()));
        }
        m.appendTail(salida);
        return salida.toString();
    }

    /** ¿Se puede poner este valor en un comando sin riesgo? */
    public static boolean valorSeguro(String valor) {
        return valor == null || valor.isBlank() || SEGURO.matcher(valor.strip()).matches();
    }
}
