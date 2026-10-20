package codice.desafios;

import codice.desafios.Desafio.Lenguaje;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Pone a prueba la solución: arma un archivo temporal con el código y los casos, lo corre con Python o Node
 * en este equipo y lee qué casos pasaron. El archivo de quien resuelve no se toca.
 */
public final class Verificador {
    public static final String MARCA = "@@CODICE@@";

    /** Cómo le fue a un caso: el resultado obtenido en JSON, o el error. */
    public record CasoResultado(int indice, boolean ok, String obtenido, String error) {
    }

    public record Resultado(List<CasoResultado> casos, int total, String error, boolean faltaPrograma) {
        public int pasados() {
            return (int) casos.stream().filter(CasoResultado::ok).count();
        }

        public boolean todoBien() {
            return error.isEmpty() && total > 0 && pasados() == total;
        }
    }

    private static final Map<Lenguaje, String> PROGRAMAS = new EnumMap<>(Lenguaje.class);

    private Verificador() {
    }

    /** El archivo que se ejecuta: el código y, detrás, el arnés de pruebas. */
    public static String programa(Desafio d, Lenguaje lenguaje, String codigo) {
        String casos = casosJson(d);
        return switch (lenguaje) {
            case PYTHON -> codigo + "\n\n" + """
                    import json as _cj
                    _casos = _cj.loads(%s)
                    for _i, _c in enumerate(_casos):
                        try:
                            _r = %s(*_cj.loads(_cj.dumps(_c["args"])))
                            _n = _cj.loads(_cj.dumps(_r, default=str))
                            print("%s" + _cj.dumps({"i": _i, "ok": _n == _c["esperado"], "obtenido": _n}, ensure_ascii=False))
                        except Exception as _e:
                            print("%s" + _cj.dumps({"i": _i, "ok": False, "error": type(_e).__name__ + ": " + str(_e)}, ensure_ascii=False))
                    """.formatted(pythonCadena(casos), d.funcionPy(), MARCA, MARCA);
            case JAVASCRIPT -> codigo + "\n\n" + """
                    const _casos = %s;
                    const _orden = (v) => Array.isArray(v) ? v.map(_orden)
                        : (v && typeof v === "object") ? Object.keys(v).sort().reduce((o, k) => (o[k] = _orden(v[k]), o), {}) : v;
                    _casos.forEach((c, i) => {
                      try {
                        const r = %s(...JSON.parse(JSON.stringify(c.args)));
                        const n = r === undefined ? null : JSON.parse(JSON.stringify(r));
                        console.log("%s" + JSON.stringify({ i, ok: JSON.stringify(_orden(n)) === JSON.stringify(_orden(c.esperado)), obtenido: n }));
                      } catch (e) {
                        console.log("%s" + JSON.stringify({ i, ok: false, error: String(e) }));
                      }
                    });
                    """.formatted(casos, d.funcionJs(), MARCA, MARCA);
        };
    }

    static String casosJson(Desafio d) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < d.casos().size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"args\":").append(d.casos().get(i).argumentos()).append(",\"esperado\":")
                    .append(d.casos().get(i).esperado()).append('}');
        }
        return sb.append(']').toString();
    }

    private static String pythonCadena(String json) {
        return "'" + json.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    /** Corre el código con el programa del lenguaje; tras {@code limite} se corta (por si hay un bucle infinito). */
    public static Resultado verificar(Desafio d, Lenguaje lenguaje, String codigo, Duration limite) {
        String programa = encontrar(lenguaje);
        if (programa == null) {
            return new Resultado(List.of(), d.casos().size(), lenguaje == Lenguaje.PYTHON
                    ? "No encuentro Python 3 en este equipo. Instálalo desde python.org (o con brew install python)."
                    : "No encuentro Node.js en este equipo. Instálalo desde nodejs.org (o con brew install node).", true);
        }
        Path temporal = null;
        try {
            temporal = Files.createTempFile("codice-desafio-", lenguaje.extension);
            Files.writeString(temporal, programa(d, lenguaje, codigo), StandardCharsets.UTF_8);
            Process proceso = new ProcessBuilder(programa, temporal.toString()).redirectErrorStream(true).start();
            byte[][] salida = new byte[1][];
            Thread lector = new Thread(() -> {
                try (InputStream in = proceso.getInputStream()) {
                    salida[0] = in.readNBytes(256 * 1024);
                } catch (IOException e) {
                    salida[0] = new byte[0];
                }
            });
            lector.setDaemon(true);
            lector.start();
            if (!proceso.waitFor(limite.toMillis(), TimeUnit.MILLISECONDS)) {
                proceso.destroyForcibly();
                return new Resultado(List.of(), d.casos().size(),
                        "Tardó más de " + limite.toSeconds() + " s y lo detuve. ¿Hay un bucle que nunca termina?", false);
            }
            lector.join(2000);
            return leer(new String(salida[0] == null ? new byte[0] : salida[0], StandardCharsets.UTF_8), d.casos().size());
        } catch (IOException e) {
            return new Resultado(List.of(), d.casos().size(), "No se pudo ejecutar: " + e.getMessage(), false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Resultado(List.of(), d.casos().size(), "Se interrumpió la verificación.", false);
        } finally {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException ignorada) {
                    // El sistema limpia los temporales.
                }
            }
        }
    }

    /** Separa las líneas del arnés de lo que imprimió el código; si no hay ninguna, la salida es el error. */
    static Resultado leer(String salida, int total) {
        List<CasoResultado> casos = new ArrayList<>();
        StringBuilder resto = new StringBuilder();
        for (String linea : salida.split("\n")) {
            int marca = linea.indexOf(MARCA);
            if (marca < 0) {
                if (!linea.isBlank()) {
                    resto.append(linea).append('\n');
                }
                continue;
            }
            try {
                Object o = codice.ia.Json.leer(linea.substring(marca + MARCA.length()).strip());
                if (o instanceof Map<?, ?> m) {
                    int i = m.get("i") instanceof Number n ? n.intValue() : casos.size();
                    casos.add(new CasoResultado(i, Boolean.TRUE.equals(m.get("ok")),
                            m.containsKey("obtenido") ? codice.ia.Json.escribir(m.get("obtenido")) : "",
                            m.get("error") == null ? "" : m.get("error").toString()));
                }
            } catch (RuntimeException e) {
                resto.append(linea).append('\n');
            }
        }
        String error = casos.isEmpty() ? (resto.length() == 0 ? "No hubo respuesta del programa." : recortar(resto.toString())) : "";
        return new Resultado(casos, total, error, false);
    }

    private static String recortar(String texto) {
        String t = texto.strip();
        return t.length() > 1500 ? "…" + t.substring(t.length() - 1500) : t;
    }

    /** Busca Python 3 o Node en los lugares de siempre; el resultado se recuerda. */
    static synchronized String encontrar(Lenguaje lenguaje) {
        if (PROGRAMAS.containsKey(lenguaje)) {
            return PROGRAMAS.get(lenguaje);
        }
        String[] candidatos = lenguaje == Lenguaje.PYTHON
                ? new String[] {"/opt/homebrew/bin/python3", "/usr/local/bin/python3", "/usr/bin/python3", "python3", "python"}
                : new String[] {"/opt/homebrew/bin/node", "/usr/local/bin/node", "/usr/bin/node", "node"};
        String hallado = null;
        for (String c : candidatos) {
            if (c.startsWith("/") && !Files.isExecutable(Path.of(c))) {
                continue;
            }
            try {
                Process p = new ProcessBuilder(c, "--version").redirectErrorStream(true).start();
                if (p.waitFor(4, TimeUnit.SECONDS) && p.exitValue() == 0) {
                    String version = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                    if (lenguaje == Lenguaje.JAVASCRIPT || version.contains("Python 3")) {
                        hallado = c;
                        break;
                    }
                } else {
                    p.destroyForcibly();
                }
            } catch (IOException | InterruptedException e) {
                // Ese candidato no existe; se prueba el siguiente.
            }
        }
        PROGRAMAS.put(lenguaje, hallado);
        return hallado;
    }
}
