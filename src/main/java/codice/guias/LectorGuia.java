package codice.guias;

import codice.comun.Html;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee una guía escrita en Markdown:
 *
 * <pre>
 * ---
 * id: docker
 * titulo: Docker desde cero
 * para: Frontend y diseño
 * nivel: Principiante
 * minutos: 40
 * resumen: Una línea que la presenta.
 * variable: app = mi-app | Nombre de tu app (minúsculas)
 * ---
 * ## Título del paso
 * Texto en Markdown sencillo: **negrita**, `código`, [enlace](https://…), listas con «- » y
 * consejos con «> ».
 *
 * ```comando            (se puede ejecutar en la consola de Códice)
 * ```terminal           (interactivo: solo se copia)
 * ```archivo Dockerfile (se crea en el proyecto)
 * ```verificar          (lo corre «Comprobar»: sale bien si termina con código 0)
 * </pre>
 */
public final class LectorGuia {
    private LectorGuia() {
    }

    public static Guia leer(String texto) {
        String t = texto.replace("\r\n", "\n");
        Map<String, String> datos = new LinkedHashMap<>();
        List<Guia.Variable> variables = new ArrayList<>();
        String cuerpo = t;
        if (t.startsWith("---\n")) {
            int fin = t.indexOf("\n---", 4);
            if (fin > 0) {
                for (String linea : t.substring(4, fin).split("\n")) {
                    int dos = linea.indexOf(':');
                    if (dos <= 0) {
                        continue;
                    }
                    String clave = linea.substring(0, dos).strip().toLowerCase(Locale.ROOT);
                    String valor = linea.substring(dos + 1).strip();
                    if (clave.equals("variable")) {
                        variables.add(variable(valor));
                    } else {
                        datos.put(clave, valor);
                    }
                }
                int salto = t.indexOf('\n', fin + 4);
                cuerpo = salto < 0 ? "" : t.substring(salto + 1);
            }
        }
        List<Guia.Paso> pasos = new ArrayList<>();
        String titulo = null;
        StringBuilder trozo = new StringBuilder();
        for (String linea : (cuerpo + "\n").split("\n", -1)) {
            if (linea.startsWith("## ") && !dentroDeCodigo(trozo)) {
                if (titulo != null) {
                    pasos.add(paso(titulo, trozo.toString()));
                }
                titulo = linea.substring(3).strip();
                trozo.setLength(0);
            } else {
                trozo.append(linea).append('\n');
            }
        }
        if (titulo != null) {
            pasos.add(paso(titulo, trozo.toString()));
        }
        int minutos;
        try {
            minutos = Integer.parseInt(datos.getOrDefault("minutos", "0").replaceAll("\\D", ""));
        } catch (NumberFormatException e) {
            minutos = 0;
        }
        String id = datos.getOrDefault("id", datos.getOrDefault("titulo", "guia"))
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]+", "-");
        return new Guia(id, datos.getOrDefault("titulo", "Guía sin título"), datos.getOrDefault("para", ""),
                datos.getOrDefault("nivel", ""), minutos, datos.getOrDefault("resumen", ""), variables, pasos);
    }

    private static Guia.Variable variable(String valor) {
        String ayuda = "";
        int barra = valor.indexOf('|');
        if (barra >= 0) {
            ayuda = valor.substring(barra + 1).strip();
            valor = valor.substring(0, barra);
        }
        int igual = valor.indexOf('=');
        String nombre = (igual < 0 ? valor : valor.substring(0, igual)).strip();
        String defecto = igual < 0 ? "" : valor.substring(igual + 1).strip();
        return new Guia.Variable(nombre, defecto, ayuda);
    }

    private static boolean dentroDeCodigo(CharSequence texto) {
        Matcher m = Pattern.compile("(?m)^```").matcher(texto);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n % 2 == 1;
    }

    private static Guia.Paso paso(String titulo, String texto) {
        List<Guia.Bloque> bloques = new ArrayList<>();
        String verificar = "";
        StringBuilder prosa = new StringBuilder();
        String[] lineas = texto.split("\n", -1);
        for (int i = 0; i < lineas.length; i++) {
            String linea = lineas[i];
            if (!linea.startsWith("```")) {
                prosa.append(linea).append('\n');
                continue;
            }
            String info = linea.substring(3).strip();
            StringBuilder codigo = new StringBuilder();
            i++;
            while (i < lineas.length && !lineas[i].startsWith("```")) {
                codigo.append(lineas[i]).append('\n');
                i++;
            }
            String contenido = codigo.toString().replaceAll("\\n+$", "");
            String tipo = info.contains(" ") ? info.substring(0, info.indexOf(' ')) : info;
            String nombre = info.contains(" ") ? info.substring(info.indexOf(' ') + 1).strip() : "";
            if (tipo.equals("verificar")) {
                verificar = contenido;
                continue;
            }
            agregarProsa(bloques, prosa);
            switch (tipo) {
                case "comando" -> bloques.add(new Guia.Bloque(Guia.Bloque.Tipo.COMANDO, "", contenido));
                case "terminal" -> bloques.add(new Guia.Bloque(Guia.Bloque.Tipo.TERMINAL, "", contenido));
                case "archivo" -> bloques.add(new Guia.Bloque(Guia.Bloque.Tipo.ARCHIVO, nombre, contenido));
                // Cualquier otro bloque (```json, ```bash) es un ejemplo para copiar.
                default -> bloques.add(new Guia.Bloque(Guia.Bloque.Tipo.TERMINAL, tipo, contenido));
            }
        }
        agregarProsa(bloques, prosa);
        return new Guia.Paso(titulo, bloques, verificar);
    }

    private static void agregarProsa(List<Guia.Bloque> bloques, StringBuilder prosa) {
        String texto = prosa.toString().strip();
        if (!texto.isEmpty()) {
            bloques.add(new Guia.Bloque(Guia.Bloque.Tipo.TEXTO, "", texto));
        }
        prosa.setLength(0);
    }

    // ---------------------------------------------------------------- Markdown sencillo a HTML

    private static final Pattern NEGRITA = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern CODIGO = Pattern.compile("`([^`]+)`");
    private static final Pattern ENLACE = Pattern.compile("\\[([^\\]]+)]\\((https://[^)\\s]+)\\)");

    /**
     * Párrafos, listas («- » y «1. »), consejos («> ») y avisos («> ⚠»). Escapa todo lo demás: el texto
     * de una guía nunca se interpreta como HTML. Los enlaces solo pueden ser https.
     */
    public static String html(String markdown, String colorCodigo, String colorConsejo, String colorAviso) {
        StringBuilder b = new StringBuilder();
        String lista = null;
        StringBuilder parrafo = new StringBuilder();
        for (String cruda : (markdown + "\n").split("\n", -1)) {
            String linea = cruda.strip();
            boolean viñeta = linea.startsWith("- ") || linea.startsWith("* ");
            boolean numero = linea.matches("\\d+[.)]\\s.*");
            if (linea.isEmpty() || viñeta || numero || linea.startsWith(">") || linea.startsWith("### ")) {
                if (parrafo.length() > 0) {
                    b.append("<p>").append(enLinea(parrafo.toString().strip(), colorCodigo)).append("</p>");
                    parrafo.setLength(0);
                }
            }
            String tipoLista = viñeta ? "ul" : numero ? "ol" : null;
            if (lista != null && !lista.equals(tipoLista)) {
                b.append("</").append(lista).append('>');
                lista = null;
            }
            if (linea.isEmpty()) {
                continue;
            }
            if (tipoLista != null) {
                if (lista == null) {
                    b.append('<').append(tipoLista).append('>');
                    lista = tipoLista;
                }
                String item = viñeta ? linea.substring(2) : linea.replaceFirst("^\\d+[.)]\\s", "");
                b.append("<li>").append(enLinea(item, colorCodigo)).append("</li>");
            } else if (linea.startsWith(">")) {
                String nota = linea.substring(1).strip();
                boolean aviso = nota.startsWith("⚠");
                b.append("<table width='100%' cellpadding='8'><tr><td bgcolor='#")
                        .append(aviso ? colorAviso : colorConsejo).append("'>")
                        .append(enLinea(nota, colorCodigo)).append("</td></tr></table>");
            } else if (linea.startsWith("### ")) {
                b.append("<h3>").append(enLinea(linea.substring(4), colorCodigo)).append("</h3>");
            } else {
                parrafo.append(linea).append(' ');
            }
        }
        if (parrafo.length() > 0) {
            b.append("<p>").append(enLinea(parrafo.toString().strip(), colorCodigo)).append("</p>");
        }
        if (lista != null) {
            b.append("</").append(lista).append('>');
        }
        return b.toString();
    }

    private static String enLinea(String texto, String colorCodigo) {
        // Primero se aparta el código para que su contenido no se interprete.
        List<String> codigos = new ArrayList<>();
        Matcher c = CODIGO.matcher(texto);
        StringBuilder sin = new StringBuilder();
        while (c.find()) {
            codigos.add(c.group(1));
            c.appendReplacement(sin, Matcher.quoteReplacement("\u0000" + (codigos.size() - 1) + "\u0000"));
        }
        c.appendTail(sin);
        String s = Html.escapar(sin.toString());
        s = NEGRITA.matcher(s).replaceAll("<b>$1</b>");
        s = ENLACE.matcher(s).replaceAll("<a href='$2'>$1</a>");
        for (int i = 0; i < codigos.size(); i++) {
            s = s.replace("\u0000" + i + "\u0000", "<code><font color='#" + colorCodigo + "'>"
                    + Html.escapar(codigos.get(i)) + "</font></code>");
        }
        return s;
    }
}
