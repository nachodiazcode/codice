package codice.editor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.swing.text.BadLocationException;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.folding.Fold;
import org.fife.ui.rsyntaxtextarea.folding.FoldParser;
import org.fife.ui.rsyntaxtextarea.folding.FoldType;

/** Pliega cada sección de Markdown, del título hasta el siguiente de su mismo nivel o mayor. */
public final class PlegadoMarkdown implements FoldParser {
    @Override
    public List<Fold> getFolds(RSyntaxTextArea area) {
        List<Fold> raiz = new ArrayList<>();
        Deque<Fold> abiertas = new ArrayDeque<>();
        Deque<Integer> niveles = new ArrayDeque<>();
        int lineas = area.getLineCount();
        boolean enBloque = false;
        try {
            for (int i = 0; i < lineas; i++) {
                int inicio = area.getLineStartOffset(i);
                int fin = area.getLineEndOffset(i);
                String linea = area.getText(inicio, Math.min(8, Math.max(0, fin - inicio)));
                if (linea.startsWith("```") || linea.startsWith("~~~")) {
                    enBloque = !enBloque;
                    continue;
                }
                int nivel = enBloque ? 0 : nivelDeTitulo(linea);
                if (nivel == 0) {
                    continue;
                }
                while (!abiertas.isEmpty() && niveles.peek() >= nivel) {
                    cerrar(area, abiertas.pop(), i - 1, raiz);
                    niveles.pop();
                }
                Fold nueva = abiertas.isEmpty()
                        ? new Fold(FoldType.FOLD_TYPE_USER_DEFINED_MIN, area, inicio)
                        : abiertas.peek().createChild(FoldType.FOLD_TYPE_USER_DEFINED_MIN, inicio);
                if (abiertas.isEmpty()) {
                    raiz.add(nueva);
                }
                abiertas.push(nueva);
                niveles.push(nivel);
            }
            while (!abiertas.isEmpty()) {
                cerrar(area, abiertas.pop(), lineas - 1, raiz);
                niveles.pop();
            }
        } catch (BadLocationException e) {
            // El texto cambió mientras se analizaba: se vuelve a intentar con el siguiente cambio.
        }
        return raiz;
    }

    /** Número de almohadillas de un título («## Algo»), o 0 si la línea no lo es. */
    static int nivelDeTitulo(String linea) {
        int n = 0;
        while (n < linea.length() && linea.charAt(n) == '#') {
            n++;
        }
        boolean titulo = n >= 1 && n <= 6 && n < linea.length() && (linea.charAt(n) == ' ' || linea.charAt(n) == '\t');
        return titulo ? n : 0;
    }

    private static void cerrar(RSyntaxTextArea area, Fold fold, int ultimaLinea, List<Fold> raiz)
            throws BadLocationException {
        int final_ = Math.max(fold.getStartOffset(), area.getLineEndOffset(Math.max(0, ultimaLinea)) - 1);
        fold.setEndOffset(final_);
        if (fold.isOnSingleLine()) {
            if (fold.getParent() == null) {
                raiz.remove(fold);
            } else {
                fold.removeFromParent();
            }
        }
    }
}
