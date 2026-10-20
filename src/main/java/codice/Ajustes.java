package codice;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.prefs.Preferences;

/** Preferencias locales: carpeta reciente, tamaño de fuente y ventana. */
public final class Ajustes {
    private final Preferences prefs = Preferences.userNodeForPackage(Aplicacion.class);
    /** El tamaño del código cuando nadie lo cambió, y al que vuelve ⌘0. */
    public static final int FUENTE_NORMAL = 13;

    private boolean activo = true;

    public int fuente() {
        return limitar(prefs.getInt("fuente", FUENTE_NORMAL));
    }

    public void fuente(int puntos) {
        if (activo) {
            prefs.putInt("fuente", limitar(puntos));
        }
    }

    public boolean barra() {
        return prefs.getBoolean("barra", true);
    }

    public void barra(boolean visible) {
        if (activo) {
            prefs.putBoolean("barra", visible);
        }
    }

    public boolean mapa() {
        return prefs.getBoolean("mapa", true);
    }

    public void mapa(boolean visible) {
        if (activo) {
            prefs.putBoolean("mapa", visible);
        }
    }

    public Path carpeta() {
        String valor = prefs.get("carpeta", "");
        if (valor.isBlank()) {
            return null;
        }
        Path ruta = Path.of(valor);
        return Files.isDirectory(ruta) ? ruta : null;
    }

    public void carpeta(Path ruta) {
        if (!activo) {
            return;
        }
        if (ruta == null) {
            prefs.remove("carpeta");
        } else {
            prefs.put("carpeta", ruta.toAbsolutePath().toString());
        }
    }

    public int[] ventana() {
        int x = prefs.getInt("x", Integer.MIN_VALUE);
        if (x == Integer.MIN_VALUE) {
            return null;
        }
        return new int[] {x, prefs.getInt("y", 40), prefs.getInt("w", 1240), prefs.getInt("h", 780)};
    }

    public void ventana(int x, int y, int ancho, int alto) {
        if (!activo) {
            return;
        }
        prefs.putInt("x", x);
        prefs.putInt("y", y);
        prefs.putInt("w", ancho);
        prefs.putInt("h", alto);
    }

    public String tema() {
        return prefs.get("tema", "letrero");
    }

    public void tema(String id) {
        if (activo && id != null) {
            prefs.put("tema", id);
        }
    }

    public boolean autocompletar() {
        return prefs.getBoolean("autocompletar", true);
    }

    public void autocompletar(boolean activoCompletar) {
        if (activo) {
            prefs.putBoolean("autocompletar", activoCompletar);
        }
    }

    /** "codice" o "ia". */
    public String modoSugerencia() {
        String modo = prefs.get("modoSugerencia", "codice");
        return "ia".equals(modo) ? "ia" : "codice";
    }

    public void modoSugerencia(String modo) {
        if (activo) {
            prefs.put("modoSugerencia", "ia".equals(modo) ? "ia" : "codice");
        }
    }

    /** Motor local que aprende del código propio. Las pruebas de pantalla no lo tocan. */
    public boolean aprender() {
        return activo && prefs.getBoolean("aprender", true);
    }

    public void aprender(boolean si) {
        if (activo) {
            prefs.putBoolean("aprender", si);
        }
    }

    /** El panel derecho del equipo: mensajes y avisos. */
    /** «aprendiz» (explica cada hallazgo) o «experto» (tabla con métricas) en el Radar de calidad. */
    public String radarModo() {
        return "experto".equals(prefs.get("radarModo", "aprendiz")) ? "experto" : "aprendiz";
    }

    public void radarModo(String modo) {
        if (activo) {
            prefs.put("radarModo", "experto".equals(modo) ? "experto" : "aprendiz");
        }
    }

    /** «mono» o «script»: la letra del editor. */
    public String tipografia() {
        return "mono".equals(prefs.get("tipografia", "script")) ? "mono" : "script";
    }

    public void tipografia(String valor) {
        if (activo) {
            prefs.put("tipografia", "script".equals(valor) ? "script" : "mono");
        }
    }

    /** La franja de pulso (proyecto, pomodoro y próxima entrega) arriba de todo. */
    public boolean franja() {
        return prefs.getBoolean("franja", true);
    }

    public void franja(boolean visible) {
        if (activo) {
            prefs.putBoolean("franja", visible);
        }
    }

    /** Si ya se mostró el aviso suave de «puedes apoyar Códice»; sale una sola vez. */
    public boolean apoyoAvisado() {
        return prefs.getBoolean("apoyoAvisado", false);
    }

    public void apoyoAvisado(boolean visto) {
        if (activo) {
            prefs.putBoolean("apoyoAvisado", visto);
        }
    }

    /** Si la Sala de música acompaña al pomodoro: suena en el foco y se pausa en el descanso. */
    public boolean salaPomodoro() {
        return prefs.getBoolean("salaPomodoro", true);
    }

    public void salaPomodoro(boolean valor) {
        if (activo) {
            prefs.putBoolean("salaPomodoro", valor);
        }
    }

    /** Si ya se preguntó (una sola vez) si se puede contar la instalación en la web. */
    public boolean comunidadPreguntada() {
        return prefs.getBoolean("comunidadPreguntada", false);
    }

    public void comunidadPreguntada(boolean valor) {
        if (activo) {
            prefs.putBoolean("comunidadPreguntada", valor);
        }
    }

    /** Si cada viernes Códice prepara el resumen semanal como borrador de correo. */
    public boolean resumenSemanal() {
        return prefs.getBoolean("resumenSemanal", false);
    }

    public void resumenSemanal(boolean activo) {
        if (this.activo) {
            prefs.putBoolean("resumenSemanal", activo);
        }
    }

    /** A quién va el borrador del resumen (la persona lo escribe; Códice no lo adivina). */
    public String resumenCorreo() {
        return prefs.get("resumenCorreo", "");
    }

    public void resumenCorreo(String correo) {
        if (activo) {
            prefs.put("resumenCorreo", correo == null ? "" : correo.strip());
        }
    }

    /** El lunes (ISO) de la última semana que ya se avisó, para no repetir el aviso. */
    public String resumenUltimo() {
        return prefs.get("resumenUltimo", "");
    }

    public void resumenUltimo(String lunes) {
        if (activo) {
            prefs.put("resumenUltimo", lunes);
        }
    }

    /** «clasico», «burbujas», «sellos» o «separadores»: cómo se ven los botones de la barra izquierda. */
    public String estiloBarra() {
        String valor = prefs.get("estiloBarra", "burbujas");
        return java.util.Set.of("clasico", "burbujas", "sellos", "separadores").contains(valor) ? valor : "burbujas";
    }

    public void estiloBarra(String valor) {
        if (activo) {
            prefs.put("estiloBarra", valor);
        }
    }

    public boolean equipo() {
        return prefs.getBoolean("equipo", false);
    }

    public void equipo(boolean visible) {
        if (activo) {
            prefs.putBoolean("equipo", visible);
        }
    }

    /** El tablero retro bajo el editor. */
    public boolean tablero() {
        return prefs.getBoolean("tablero", true);
    }

    public void tablero(boolean visible) {
        if (activo) {
            prefs.putBoolean("tablero", visible);
        }
    }

    public String claveIa() {
        return prefs.get("claveIa", "");
    }

    public void claveIa(String clave) {
        if (!activo) {
            return;
        }
        if (clave == null || clave.isBlank()) {
            prefs.remove("claveIa");
        } else {
            prefs.put("claveIa", clave.trim());
        }
    }

    public String oficio() {
        return prefs.get("oficio", "");
    }

    public void oficio(String id) {
        if (activo && id != null) {
            prefs.put("oficio", id);
        }
    }

    public String oficioDescartado(java.nio.file.Path ruta) {
        if (ruta == null) {
            return "";
        }
        return prefs.get(claveOficio(ruta), "");
    }

    public void descartarOficio(java.nio.file.Path ruta, String id) {
        if (activo && ruta != null && id != null) {
            prefs.put(claveOficio(ruta), id);
        }
    }

    private static String claveOficio(java.nio.file.Path ruta) {
        return "oficio-" + Integer.toHexString(ruta.toAbsolutePath().normalize().toString().hashCode());
    }

    /** Las pruebas de pantalla no deben pisar la carpeta del usuario. */
    public void suspender() {
        activo = false;
    }

    public boolean suspendido() {
        return !activo;
    }

    private static int limitar(int puntos) {
        return Math.max(10, Math.min(32, puntos));
    }
}
