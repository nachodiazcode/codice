package codice.editor;

/** Nombres de archivo según el formato elegido al guardar. */
public final class NombreArchivo {
    private NombreArchivo() {
    }

    /** Quita la última extensión («app.test.js» → «app.test»); los archivos ocultos como «.env» se respetan. */
    public static String sinExtension(String nombre) {
        int punto = nombre.lastIndexOf('.');
        return punto > 0 ? nombre.substring(0, punto) : nombre;
    }

    public static boolean tieneExtension(String nombre) {
        int punto = nombre.lastIndexOf('.');
        return punto > 0 && punto < nombre.length() - 1;
    }

    /** Nombre que se propone: conserva el actual si ya es de ese formato; si no, cambia la extensión. */
    public static String sugerido(String nombreActual, Lenguaje elegido) {
        String base = nombreActual == null || nombreActual.isBlank() ? "sin-titulo" : nombreActual.replace(' ', '-');
        if (tieneExtension(base) && Lenguaje.porNombre(base) == elegido) {
            return base;
        }
        return sinExtension(base) + elegido.extension;
    }

    /** Si quien guarda escribió un nombre sin extensión, se le pone la del formato elegido. */
    public static String completar(String nombre, Lenguaje elegido) {
        return tieneExtension(nombre) || nombre.startsWith(".") ? nombre : nombre + elegido.extension;
    }
}
