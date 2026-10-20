package codice.ui;

import codice.Ajustes;
import codice.TemaInterfaz;
import codice.tema.Paleta;
import codice.editor.Comentarios;
import codice.editor.Lenguaje;
import codice.editor.Rendimiento;
import codice.editor.Rendimiento.Nivel;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rtextarea.RTextAreaEditorKit;
import org.fife.ui.rtextarea.RTextScrollPane;

/** Una pestaña: archivo, editor, números de línea y mapa. */
final class Documento {
    interface Oyente {
        void documentoEditado(Documento documento);

        void cursorMovido(Documento documento);
    }

    final RSyntaxTextArea area = new RSyntaxTextArea();
    final RTextScrollPane scroll = new RTextScrollPane(area);
    final Mapa mapa = new Mapa(area, scroll);
    final JPanel panel = new JPanel(new BorderLayout());

    Path ruta;
    String alias = "sin título";
    Lenguaje lenguaje = Lenguaje.TEXTO;
    String finLinea = "\n";
    String codificacion = "UTF-8";
    boolean sucio;
    private boolean cargando;
    private final Oyente oyente;
    private final Sugeridor sugeridor;
    final CursoresMultiples cursores;
    final EmmetEditor emmet;
    /** Cuánto adorno aguanta el texto cargado; se decide al cargar. */
    Nivel nivel = Nivel.NORMAL;
    private boolean mapaPedido = true;
    private final Map<KeyStroke, Object> originales = new LinkedHashMap<>();
    private final Set<String> accionesInstaladas = new HashSet<>();
    private boolean actualizacionPendiente;
    private static final int[] CURSIVAS = {
        Token.RESERVED_WORD, Token.RESERVED_WORD_2, Token.ANNOTATION, Token.MARKUP_TAG_ATTRIBUTE,
        Token.COMMENT_EOL, Token.COMMENT_MULTILINE, Token.COMMENT_DOCUMENTATION, Token.MARKUP_COMMENT
    };
    private static Theme tema;

    static {
        org.fife.ui.rsyntaxtextarea.folding.FoldParserManager.get().addFoldParserMapping(
                org.fife.ui.rsyntaxtextarea.SyntaxConstants.SYNTAX_STYLE_MARKDOWN,
                new codice.editor.PlegadoMarkdown());
    }

    Documento(Oyente oyente, Ajustes ajustes) {
        this.oyente = oyente;
        this.sugeridor = new Sugeridor(this, ajustes);
        panel.setOpaque(true);
        panel.setBackground(TemaInterfaz.EDITOR);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(mapa, BorderLayout.EAST);
        prepararEditor(ajustes.fuente());
        cursores = new CursoresMultiples(area, sugeridor::ocultar, () -> oyente.cursorMovido(this));
        emmet = new EmmetEditor(area, () -> lenguaje,
                () -> cursores.activo() || sugeridor.enFragmento() || cargando, sugeridor::ocultar);
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                marcar();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                marcar();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                marcar();
            }
        });
        area.addCaretListener(e -> oyente.cursorMovido(this));
        area.getDocument().addUndoableEditListener(e -> actualizarEstado());
        sugeridor.instalar();
    }

    boolean estaCargando() {
        return cargando;
    }

    void sugerir() {
        area.requestFocusInWindow();
        javax.swing.SwingUtilities.invokeLater(sugeridor::forzar);
    }

    void fragmentos() {
        area.requestFocusInWindow();
        javax.swing.SwingUtilities.invokeLater(sugeridor::fragmentos);
    }

    void ocultarSugerencias() {
        sugeridor.ocultar();
    }

    void cerrar() {
        emmet.cerrar();
        sugeridor.cerrar();
    }

    /** Expande la abreviatura Emmet antes del cursor, o pasa al siguiente campo si ya hay una abierta. */
    void expandirEmmet() {
        area.requestFocusInWindow();
        emmet.expandir();
    }

    void envolverEmmet() {
        emmet.envolver();
    }

    void deshacer() {
        sugeridor.ocultar();
        if (area.canUndo()) {
            area.undoLastAction();
            oyente.documentoEditado(this);
        }
    }

    void rehacer() {
        sugeridor.ocultar();
        if (area.canRedo()) {
            area.redoLastAction();
            oyente.documentoEditado(this);
        }
    }

    private void actualizarEstado() {
        if (actualizacionPendiente) {
            return;
        }
        actualizacionPendiente = true;
        javax.swing.SwingUtilities.invokeLater(() -> {
            actualizacionPendiente = false;
            oyente.documentoEditado(this);
        });
    }

    void cargar(String texto, String fin, String codigo, Lenguaje lenguaje, Path ruta) {
        sugeridor.ocultar();
        this.ruta = ruta;
        this.finLinea = fin == null ? "\n" : fin;
        this.codificacion = codigo == null ? "UTF-8" : codigo;
        cursores.limpiar();
        emmet.cerrar();
        // El nivel va primero: con el plegado y los colores ya apagados, setText no recorre el archivo entero.
        aplicarNivel(Rendimiento.evaluar(texto));
        fijarLenguaje(lenguaje == null ? Lenguaje.TEXTO : lenguaje);
        cargando = true;
        try {
            area.setText(texto == null ? "" : texto);
            area.setCaretPosition(0);
            area.discardAllEdits();
            sucio = false;
        } finally {
            cargando = false;
        }
        oyente.documentoEditado(this);
        oyente.cursorMovido(this);
    }

    void fijarLenguaje(Lenguaje nuevo) {
        sugeridor.ocultar();
        lenguaje = nuevo == null ? Lenguaje.TEXTO : nuevo;
        area.setSyntaxEditingStyle(estiloActual());
        area.setTabSize(lenguaje.espacios);
        area.setTabsEmulated(true);
    }

    private String estiloActual() {
        return nivel.colorear ? lenguaje.estilo : org.fife.ui.rsyntaxtextarea.SyntaxConstants.SYNTAX_STYLE_NONE;
    }

    /** Apaga lo que recorre el documento entero cuando el archivo es grande. */
    private void aplicarNivel(Nivel nuevo) {
        nivel = nuevo;
        boolean completo = !nuevo.recortado();
        area.setCodeFoldingEnabled(nuevo.plegado);
        scroll.setFoldIndicatorEnabled(nuevo.plegado);
        scroll.getGutter().setFoldIndicatorEnabled(nuevo.plegado);
        area.setMarkOccurrences(completo);
        area.setAnimateBracketMatching(completo);
        area.setBracketMatchingEnabled(nuevo.colorear);
        area.setHighlightCurrentLine(nuevo != Nivel.MINIMO);
        mapaVisible(mapaPedido);
    }

    boolean modoRecortado() {
        return nivel.recortado();
    }

    void fijarEspacios(int espacios) {
        area.setTabSize(Math.max(1, espacios));
        area.setTabsEmulated(true);
    }

    void ciclarEspacios() {
        int n = area.getTabSize();
        int siguiente = n == 2 ? 4 : n == 4 ? 8 : 2;
        fijarEspacios(siguiente);
        oyente.cursorMovido(this);
    }

    void ciclarFin() {
        finLinea = "\r\n".equals(finLinea) ? "\n" : "\r\n";
        if (!sucio) {
            sucio = true;
        }
        oyente.documentoEditado(this);
    }

    String nombreVisible() {
        if (ruta != null && ruta.getFileName() != null) {
            return ruta.getFileName().toString();
        }
        return alias == null || alias.isBlank() ? "sin título" : alias;
    }

    String tituloPestaña() {
        return (sucio ? "● " : "") + nombreVisible();
    }

    void marcarLimpio() {
        sucio = false;
        oyente.documentoEditado(this);
    }

    void alternarComentario() {
        if (lenguaje.prefijoComentario == null) {
            return;
        }
        try {
            int inicio = area.getSelectionStart();
            int fin = area.getSelectionEnd();
            int lineaInicio = area.getLineOfOffset(inicio);
            int lineaFin = area.getLineOfOffset(fin);
            if (fin > inicio && area.getLineStartOffset(lineaFin) == fin && lineaFin > lineaInicio) {
                lineaFin--;
            }
            area.beginAtomicEdit();
            try {
                for (int linea = lineaFin; linea >= lineaInicio; linea--) {
                int a = area.getLineStartOffset(linea);
                int b = area.getLineEndOffset(linea);
                String texto = area.getText(a, b - a);
                boolean salto = texto.endsWith("\n");
                if (salto) {
                    texto = texto.substring(0, texto.length() - 1);
                }
                String nueva = Comentarios.alternarLinea(texto, lenguaje.prefijoComentario, lenguaje.sufijoComentario);
                if (salto) {
                    nueva = nueva + "\n";
                }
                    area.replaceRange(nueva, a, b);
                }
            } finally {
                area.endAtomicEdit();
            }
        } catch (BadLocationException ignored) {
            // La selección dejó de ser válida.
        }
    }

    void duplicarLinea() {
        try {
            int cursor = area.getCaretPosition();
            int seleccion = area.getSelectionStart();
            int extremo = area.getSelectionEnd();
            int primera = area.getLineOfOffset(seleccion);
            int ultima = area.getLineOfOffset(extremo);
            boolean haySeleccion = seleccion != extremo;
            if (haySeleccion && ultima > primera && area.getLineStartOffset(ultima) == extremo) {
                ultima--;
            }
            int inicio = area.getLineStartOffset(primera);
            int fin = area.getLineEndOffset(ultima);
            String texto = area.getText(inicio, fin - inicio);
            boolean salto = texto.endsWith("\n");
            int copia = fin + (salto ? 0 : 1);
            area.beginAtomicEdit();
            try {
                area.insert(salto ? texto : "\n" + texto, fin);
                if (haySeleccion) {
                    area.select(copia, copia + texto.length());
                } else {
                    area.setCaretPosition(copia + cursor - inicio);
                }
            } finally {
                area.endAtomicEdit();
            }
        } catch (BadLocationException ignored) {
            // Nada que duplicar.
        }
    }

    /** ⌘D: sin selección elige la palabra; con selección suma un cursor en la siguiente igual (da la vuelta). */
    void seleccionarSiguiente() {
        cursores.sumarSiguiente();
    }

    void seleccionarTodasIguales() {
        cursores.todasIguales();
    }

    void cursorArriba() {
        cursores.sumarEnLinea(true);
    }

    void cursorAbajo() {
        cursores.sumarEnLinea(false);
    }

    void cursorAlFinalDeLineas() {
        cursores.alFinalDeCadaLinea();
    }

    void copiar() {
        if (!cursores.copiar()) {
            area.copy();
        }
    }

    void cortar() {
        if (!cursores.cortar()) {
            area.cut();
        }
    }

    void pegar() {
        if (!cursores.pegar()) {
            area.paste();
        }
    }

    /** Símbolos del archivo abierto, leídos del documento sin copiarlo. */
    java.util.List<codice.editor.Simbolos.Simbolo> simbolos() {
        javax.swing.text.Segment segmento = new javax.swing.text.Segment();
        segmento.setPartialReturn(false);
        try {
            area.getDocument().getText(0, area.getDocument().getLength(), segmento);
        } catch (BadLocationException e) {
            return java.util.List.of();
        }
        return codice.editor.Simbolos.extraer(segmento, lenguaje);
    }

    /** La palabra bajo el cursor, o la selección si es corta y de una sola línea. */
    String palabraBajoElCursor() {
        String seleccion = area.getSelectedText();
        if (seleccion != null && !seleccion.isBlank() && seleccion.length() <= 80 && seleccion.indexOf('\n') < 0) {
            return seleccion.strip();
        }
        javax.swing.text.Segment segmento = new javax.swing.text.Segment();
        try {
            area.getDocument().getText(0, area.getDocument().getLength(), segmento);
        } catch (BadLocationException e) {
            return "";
        }
        codice.editor.Cursores.Sel palabra = codice.editor.Cursores.palabraEn(segmento, area.getCaretPosition());
        return palabra == null ? "" : segmento.subSequence(palabra.inicio(), palabra.fin()).toString();
    }

    /** Lleva el cursor al inicio de la línea (empezando en 1) y la deja a la vista, desplegada. */
    void irALinea(int linea) {
        int destino = Math.max(1, Math.min(area.getLineCount(), linea));
        try {
            int desplazamiento = area.getLineStartOffset(destino - 1);
            area.getFoldManager().ensureOffsetNotInClosedFold(desplazamiento);
            area.setCaretPosition(desplazamiento);
            area.requestFocusInWindow();
        } catch (BadLocationException ignorada) {
            // La línea ya no está.
        }
    }

    void plegar() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaCollapseFoldAction);
    }

    void desplegar() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaExpandFoldAction);
    }

    void plegarTodo() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaCollapseAllFoldsAction);
    }

    void desplegarTodo() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaExpandAllFoldsAction);
    }

    void plegarComentarios() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaCollapseAllCommentFoldsAction);
    }

    void borrarLinea() {
        ejecutar(RTextAreaEditorKit.rtaDeleteLineAction);
    }

    void moverLinea(boolean arriba) {
        ejecutar(arriba ? RTextAreaEditorKit.rtaLineUpAction : RTextAreaEditorKit.rtaLineDownAction);
    }

    void irAlPar() {
        ejecutar(org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit.rstaGoToMatchingBracketAction);
    }

    /** ⌘] y ⌘[: suma o quita un nivel de sangría a cada línea tocada por la selección. */
    void sangrar(boolean mas) {
        String unidad = " ".repeat(area.getTabSize());
        try {
            int inicio = area.getSelectionStart();
            int fin = area.getSelectionEnd();
            int lineaInicio = area.getLineOfOffset(inicio);
            int lineaFin = area.getLineOfOffset(fin);
            if (fin > inicio && area.getLineStartOffset(lineaFin) == fin && lineaFin > lineaInicio) {
                lineaFin--;
            }
            area.beginAtomicEdit();
            try {
                for (int linea = lineaFin; linea >= lineaInicio; linea--) {
                    int a = area.getLineStartOffset(linea);
                    if (mas) {
                        area.insert(unidad, a);
                        continue;
                    }
                    int b = area.getLineEndOffset(linea);
                    String texto = area.getText(a, b - a);
                    int quitar = 0;
                    if (texto.startsWith("\t")) {
                        quitar = 1;
                    } else {
                        while (quitar < unidad.length() && quitar < texto.length() && texto.charAt(quitar) == ' ') {
                            quitar++;
                        }
                    }
                    if (quitar > 0) {
                        area.replaceRange("", a, a + quitar);
                    }
                }
            } finally {
                area.endAtomicEdit();
            }
            int a = area.getLineStartOffset(lineaInicio);
            int b = area.getLineEndOffset(lineaFin);
            if (b > a && area.getText(b - 1, 1).equals("\n")) {
                b--;
            }
            if (fin > inicio) {
                area.select(a, b);
            }
        } catch (BadLocationException ignored) {
            // La selección dejó de ser válida.
        }
    }

    private void ejecutar(String id) {
        Action accion = area.getActionMap().get(id);
        if (accion != null) {
            accion.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, id));
        }
    }

    void aplicarFuente(int puntos) {
        Font fuente = TemaInterfaz.fuenteEditor(puntos);
        try {
            tema = Theme.load(new ByteArrayInputStream(Paleta.actual().xml().getBytes(StandardCharsets.UTF_8)), fuente);
        } catch (IOException e) {
            tema = null;
        }
        if (tema != null) {
            tema.baseFont = fuente;
            tema.apply(area);
        } else {
            area.setFont(fuente);
            area.setBackground(TemaInterfaz.EDITOR);
            area.setCurrentLineHighlightColor(TemaInterfaz.ELEVADO);
            area.setSelectionColor(TemaInterfaz.MARCA);
        }
        area.setSyntaxEditingStyle(estiloActual());
        ponerCursiva(puntos);
        area.setForeground(TemaInterfaz.TEXTO);
        area.setCaretColor(Paleta.actual().caret());
        scroll.getGutter().setBackground(TemaInterfaz.EDITOR);
        scroll.getGutter().setLineNumberFont(fuente);
        panel.setBackground(TemaInterfaz.EDITOR);
        mapa.setBackground(TemaInterfaz.EDITOR);
    }

    /** Como en Operator Mono: palabras clave, atributos, anotaciones y comentarios en cursiva de escritura. */
    private void ponerCursiva(int puntos) {
        Font cursiva = TemaInterfaz.fuenteCursiva(puntos);
        SyntaxScheme esquema = area.getSyntaxScheme();
        for (int tipo : CURSIVAS) {
            Style estilo = esquema.getStyle(tipo);
            if (estilo != null) {
                estilo.font = cursiva;
            }
        }
        area.setSyntaxScheme(esquema);
    }

    void mapaVisible(boolean pedido) {
        mapaPedido = pedido;
        boolean visible = pedido && nivel.mapa;
        mapa.setVisible(visible);
        scroll.setVerticalScrollBarPolicy(visible
                ? javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER
                : javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
    }

    private void marcar() {
        if (cargando || sucio) {
            return;
        }
        sucio = true;
        oyente.documentoEditado(this);
    }

    private void prepararEditor(int puntos) {
        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        scroll.setLineNumbersEnabled(true);
        scroll.setFoldIndicatorEnabled(true);
        scroll.getGutter().setFoldIndicatorEnabled(true);
        area.setCodeFoldingEnabled(true);
        area.setAntiAliasingEnabled(true);
        // El ancho de cada letra se mide como se dibuja (7,09 px y no 7): sin esto aparecen huecos entre palabras.
        area.setFractionalFontMetricsEnabled(true);
        area.setAutoIndentEnabled(true);
        area.setCloseCurlyBraces(true);
        area.setCloseMarkupTags(true);
        area.setClearWhitespaceLinesEnabled(true);
        area.setHighlightCurrentLine(true);
        area.setBracketMatchingEnabled(true);
        area.setAnimateBracketMatching(true);
        area.setMarkOccurrences(true);
        area.setPaintMarkOccurrencesBorder(false);
        area.setMarginLineEnabled(false);
        area.setTabsEmulated(true);
        area.setTabSize(2);
        aplicarFuente(puntos);
        instalarPopup();
        mapaVisible(true);
    }

    private void instalarPopup() {
        JPopupMenu menu = new JPopupMenu();
        menu.add(accion("Deshacer", RTextAreaEditorKit.rtaUndoAction));
        menu.add(accion("Rehacer", RTextAreaEditorKit.rtaRedoAction));
        menu.addSeparator();
        menu.add(new AbstractAction("Cortar") {
            @Override
            public void actionPerformed(ActionEvent e) {
                cortar();
            }
        });
        menu.add(new AbstractAction("Copiar") {
            @Override
            public void actionPerformed(ActionEvent e) {
                copiar();
            }
        });
        menu.add(new AbstractAction("Pegar") {
            @Override
            public void actionPerformed(ActionEvent e) {
                pegar();
            }
        });
        menu.addSeparator();
        menu.add(new AbstractAction("Sugerir código y fragmentos") {
            @Override
            public void actionPerformed(ActionEvent e) {
                sugerir();
            }
        });
        menu.add(new AbstractAction("Ver fragmentos del lenguaje") {
            @Override
            public void actionPerformed(ActionEvent e) {
                fragmentos();
            }
        });
        menu.addSeparator();
        menu.add(new AbstractAction("Comentar línea") {
            @Override
            public void actionPerformed(ActionEvent e) {
                alternarComentario();
            }
        });
        menu.add(new AbstractAction("Duplicar línea") {
            @Override
            public void actionPerformed(ActionEvent e) {
                duplicarLinea();
            }
        });
        area.setPopupMenu(menu);
    }

    private Action accion(String nombre, String id) {
        Action original = area.getActionMap().get(id);
        if (original == null) {
            return new AbstractAction(nombre) {
                @Override
                public void actionPerformed(ActionEvent e) {
                }
            };
        }
        original.putValue(Action.NAME, nombre);
        return original;
    }

    /**
     * Pone los atajos de Códice en el editor. Van aquí además del menú porque el editor
     * atiende primero sus propias teclas: sin esto, ⌘D seguiría borrando la línea.
     */
    void instalarAtajos(Map<KeyStroke, Runnable> teclas) {
        instalarAtajos(teclas, teclas.keySet());
    }

    void instalarAtajos(Map<KeyStroke, Runnable> teclas, Set<KeyStroke> reservadas) {
        var mapa = area.getInputMap();
        var acciones = area.getActionMap();
        for (Map.Entry<KeyStroke, Object> original : originales.entrySet()) {
            if (original.getValue() == null) {
                mapa.remove(original.getKey());
            } else {
                mapa.put(original.getKey(), original.getValue());
            }
        }
        originales.clear();
        for (String id : accionesInstaladas) {
            acciones.remove(id);
        }
        accionesInstaladas.clear();
        String ninguno = "codice.atajo.ninguno";
        if (!reservadas.isEmpty()) {
            acciones.put(ninguno, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent evento) {
                }
            });
            accionesInstaladas.add(ninguno);
        }
        for (KeyStroke tecla : reservadas) {
            originales.put(tecla, mapa.get(tecla));
            mapa.put(tecla, ninguno);
        }
        int n = 0;
        for (Map.Entry<KeyStroke, Runnable> e : teclas.entrySet()) {
            String id = "codice.atajo." + n++;
            Runnable accion = e.getValue();
            acciones.put(id, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent evento) {
                    accion.run();
                }
            });
            if (!originales.containsKey(e.getKey())) {
                originales.put(e.getKey(), mapa.get(e.getKey()));
            }
            mapa.put(e.getKey(), id);
            accionesInstaladas.add(id);
        }
    }
}
