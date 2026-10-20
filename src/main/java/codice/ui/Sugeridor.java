package codice.ui;

import codice.comun.Html;
import codice.Ajustes;
import codice.TemaInterfaz;
import codice.editor.Fragmentos;
import codice.editor.Lenguaje;
import codice.editor.Oficio;
import codice.editor.Vocabulario;
import codice.ia.Completar;
import codice.ia.MotorLocal;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import org.fife.ui.autocomplete.AutoCompletion;
import org.fife.ui.autocomplete.BasicCompletion;
import org.fife.ui.autocomplete.Completion;
import org.fife.ui.autocomplete.DefaultCompletionProvider;
import org.fife.ui.autocomplete.DescWindowVisibility;
import org.fife.ui.autocomplete.TemplateCompletion;

/** AutoComplete aporta la lista, la ayuda y los campos enlazados de los fragmentos. */
final class Sugeridor {
    private static final String ES_IA = "IA";
    private static final KeyStroke TAB = KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0);
    private final Documento documento;
    private final Ajustes ajustes;
    final Proveedor proveedor = new Proveedor();
    final Complecion completador = new Complecion();
    private final Timer espera;
    private final List<SwingWorker<?, ?>> tareas = new ArrayList<>();
    private Peticion peticion;
    private List<Vocabulario.Opcion> locales = List.of();
    private Vocabulario.Opcion ia;
    private long revision;
    private boolean interno;
    private boolean cerrado;
    private boolean catalogo;
    private Object tabFragmento;

    private record Peticion(long revision, int cursor, Lenguaje lenguaje, String prefijo, String antes,
                            String oficio, String modo, boolean aprender) {
    }

    Sugeridor(Documento documento, Ajustes ajustes) {
        this.documento = documento;
        this.ajustes = ajustes;
        espera = new Timer(180, e -> mostrar(false));
        espera.setRepeats(false);
        completador.setAutoActivationEnabled(false);
        completador.setAutoCompleteSingleChoices(false);
        completador.setParameterAssistanceEnabled(true);
        completador.setDescWindowVisibility(DescWindowVisibility.ALWAYS);
        completador.setChoicesWindowSize(420, 220);
        completador.setDescriptionWindowSize(400, 260);
        completador.setTriggerKey(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, KeyEvent.ALT_DOWN_MASK));
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        completador.setListCellRenderer((list, valor, index, selected, focus) -> {
            var etiqueta = (javax.swing.JLabel) renderer.getListCellRendererComponent(
                    list, valor, index, selected, focus);
            Completion opcion = (Completion) valor;
            String detalle = opcion instanceof TemplateCompletion fragmento ? fragmento.getShortDescription()
                    : opcion instanceof BasicCompletion palabra ? palabra.getShortDescription() : "";
            etiqueta.setText("<html><b>" + Html.escapar(opcion.getInputText()) + "</b>  "
                    + Html.escapar(detalle == null ? "" : detalle) + "</html>");
            etiqueta.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
            etiqueta.setBackground(selected ? TemaInterfaz.MARCA : TemaInterfaz.ELEVADO);
            etiqueta.setForeground(TemaInterfaz.TEXTO);
            return etiqueta;
        });
    }

    void instalar() {
        completador.install(documento.area);
        documento.area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                editar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                editar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        documento.area.addCaretListener(e -> {
            if (!interno && peticion != null && !vigente(peticion)) {
                invalidar();
                completador.cerrarLista();
            }
        });
        documento.area.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                ocultar();
            }
        });
        // Esc cancela también peticiones que aún no han terminado.
        documento.area.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    espera.stop();
                    invalidar();
                }
            }
        });
    }

    void forzar() {
        mostrar(true);
    }

    void fragmentos() {
        espera.stop();
        if (habilitado() && !editandoFragmento() && documento.area.isShowing()
                && documento.area.isFocusOwner()) {
            invalidar();
            catalogo = true;
            completador.setDescriptionWindowColor(TemaInterfaz.ELEVADO);
            completador.doCompletion();
        }
    }

    void ocultar() {
        espera.stop();
        invalidar();
        completador.hideChildWindows();
        tabFragmento = null;
        catalogo = false;
    }

    void cerrar() {
        ocultar();
        cerrado = true;
        completador.uninstall();
    }

    private boolean habilitado() {
        return !cerrado && ajustes.autocompletar() && !documento.estaCargando()
                && documento.nivel != codice.editor.Rendimiento.Nivel.MINIMO && !documento.cursores.activo()
                && !documento.emmet.previaActiva() && !documento.emmet.sesionActiva()
                && documento.area.isEditable() && documento.area.getSelectionStart() == documento.area.getSelectionEnd();
    }

    /** Si hay un fragmento con campos abierto: Tab le pertenece. */
    boolean enFragmento() {
        return editandoFragmento();
    }

    private boolean editandoFragmento() {
        return tabFragmento != null && tabFragmento.equals(documento.area.getInputMap().get(TAB));
    }

    /** En CSS y HTML los nombres llevan guiones («font-size», «aria-label»). */
    private boolean conGuiones() {
        return switch (documento.lenguaje) {
            case CSS, SASS, LESS, HTML, VUE, SVELTE -> true;
            default -> false;
        };
    }

    private boolean dentroPalabra() {
        int cursor = documento.area.getCaretPosition();
        try {
            return cursor < documento.area.getDocument().getLength()
                    && proveedor.isValidChar(documento.area.getText(cursor, 1).charAt(0));
        } catch (BadLocationException e) {
            return false;
        }
    }

    private void editar() {
        revision++;
        if (interno) {
            return;
        }
        catalogo = false;
        invalidar();
        if (!habilitado() || editandoFragmento()) {
            espera.stop();
            return;
        }
        espera.restart();
    }

    private void invalidar() {
        peticion = null;
        locales = List.of();
        ia = null;
        // cancel() puede llamar done() inmediatamente en el EDT.
        List<SwingWorker<?, ?>> pendientes = List.copyOf(tareas);
        tareas.clear();
        for (SwingWorker<?, ?> tarea : pendientes) {
            tarea.cancel(true);
        }
    }

    private void mostrar(boolean forzado) {
        espera.stop();
        if (!habilitado() || editandoFragmento() || dentroPalabra() || !documento.area.isShowing()
                || !documento.area.isFocusOwner()) {
            return;
        }
        String prefijo = proveedor.getAlreadyEnteredText(documento.area);
        if (prefijo.length() < (forzado ? 1 : 2)) {
            ocultar();
            return;
        }
        invalidar();
        catalogo = false;
        Peticion actual = new Peticion(revision, documento.area.getCaretPosition(), documento.lenguaje,
                prefijo, alrededor(), ajustes.oficio(), ajustes.modoSugerencia(), ajustes.aprender());
        peticion = actual;
        completador.setDescriptionWindowColor(TemaInterfaz.ELEVADO);
        completador.doCompletion();
        List<Vocabulario.Opcion> opciones = palabras(prefijo);
        if (actual.aprender() && MotorLocal.unico().activo()) {
            pedirLocal(actual, opciones);
        }
        if ("ia".equals(actual.modo())) {
            pedirIa(actual);
        }
    }

    private boolean vigente(Peticion actual) {
        return actual == peticion && habilitado() && !editandoFragmento()
                && documento.area.isFocusOwner() && documento.area.isShowing()
                && actual.revision() == revision && actual.cursor() == documento.area.getCaretPosition()
                && actual.lenguaje() == documento.lenguaje && actual.oficio().equals(ajustes.oficio())
                && actual.modo().equals(ajustes.modoSugerencia()) && actual.aprender() == ajustes.aprender();
    }

    private List<Vocabulario.Opcion> palabras(String prefijo) {
        return Vocabulario.buscar(documento.lenguaje, Oficio.porId(ajustes.oficio()), prefijo, alrededor());
    }

    private void pedirLocal(Peticion actual, List<Vocabulario.Opcion> opciones) {
        SwingWorker<List<MotorLocal.Sugerencia>, Void> tarea = new SwingWorker<>() {
            @Override
            protected List<MotorLocal.Sugerencia> doInBackground() {
                return MotorLocal.unico().sugerir(actual.lenguaje().nombre, actual.prefijo(), actual.antes(),
                        opciones.stream().map(Vocabulario.Opcion::titulo).toList());
            }

            @Override
            protected void done() {
                tareas.remove(this);
                if (isCancelled() || !vigente(actual)) {
                    return;
                }
                try {
                    Map<String, Vocabulario.Opcion> orden = new LinkedHashMap<>();
                    for (MotorLocal.Sugerencia sugerencia : get()) {
                        if (!sugerencia.palabra().regionMatches(true, 0, actual.prefijo(), 0, actual.prefijo().length())) {
                            continue;
                        }
                        Vocabulario.Opcion previa = opciones.stream()
                                .filter(o -> o.titulo().equals(sugerencia.palabra())).findFirst().orElse(null);
                        orden.put(sugerencia.palabra(), previa != null ? previa
                                : new Vocabulario.Opcion(sugerencia.palabra(), "aprendida", sugerencia.palabra()));
                    }
                    for (Vocabulario.Opcion opcion : opciones) {
                        orden.putIfAbsent(opcion.titulo(), opcion);
                    }
                    locales = List.copyOf(orden.values());
                    completador.doCompletion();
                } catch (Exception ignored) {
                    // Los fragmentos y el vocabulario siguen disponibles.
                }
            }
        };
        tareas.add(tarea);
        tarea.execute();
    }

    private void pedirIa(Peticion actual) {
        String clave = ajustes.claveIa().isBlank() ? Completar.claveDisponible() : ajustes.claveIa();
        if (clave.isBlank()) {
            return;
        }
        SwingWorker<String, Void> tarea = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                return Completar.pedir(clave, actual.lenguaje().nombre, actual.antes());
            }

            @Override
            protected void done() {
                tareas.remove(this);
                if (isCancelled() || !vigente(actual)) {
                    return;
                }
                try {
                    String texto = get();
                    if (!texto.isBlank() && !texto.equals(actual.prefijo())) {
                        String insercion = texto.startsWith(actual.prefijo()) ? texto : actual.prefijo() + texto;
                        ia = new Vocabulario.Opcion(actual.prefijo() + " · completar con IA", ES_IA, insercion);
                        completador.doCompletion();
                    }
                } catch (Exception ignored) {
                    // La edición local funciona también sin red.
                }
            }
        };
        tareas.add(tarea);
        tarea.execute();
    }

    private String alrededor() {
        try {
            int fin = documento.area.getCaretPosition();
            int inicio = Math.max(0, fin - 1500);
            return documento.area.getText(inicio, fin - inicio);
        } catch (BadLocationException e) {
            return "";
        }
    }

    private void contarEleccion(Palabra palabra) {
        if (!ajustes.aprender() || ES_IA.equals(palabra.opcion.detalle())) {
            return;
        }
        List<String> saltadas = new ArrayList<>();
        for (Completion opcion : proveedor.getCompletions(documento.area)) {
            if (opcion instanceof Palabra anterior && !ES_IA.equals(anterior.opcion.detalle())) {
                if (anterior.opcion.titulo().equals(palabra.opcion.titulo())) {
                    break;
                }
                saltadas.add(anterior.opcion.titulo());
            }
        }
        try {
            int inicio = documento.area.getCaretPosition() - proveedor.getAlreadyEnteredText(documento.area).length();
            int desde = Math.max(0, inicio - 400);
            String antes = documento.area.getText(desde, inicio - desde);
            MotorLocal.unico().elegida(documento.lenguaje.nombre, palabra.opcion.titulo(), saltadas, antes);
        } catch (BadLocationException ignored) {
            // El cursor ya no corresponde a la sugerencia.
        }
    }


    final class Proveedor extends DefaultCompletionProvider {
        @Override
        protected boolean isValidChar(char c) {
            return Character.isLetterOrDigit(c) || c == '_' || c == '$' || (c == '-' && conGuiones());
        }

        @Override
        protected List<Completion> getCompletionsImpl(JTextComponent componente) {
            List<Completion> salida = new ArrayList<>();
            if (!habilitado() || editandoFragmento() || (!catalogo && dentroPalabra())) {
                return salida;
            }
            String prefijo = getAlreadyEnteredText(componente);
            if (prefijo.isBlank() && !catalogo) {
                return salida;
            }
            List<Fragmentos.Fragmento> fragmentos = catalogo ? Fragmentos.para(documento.lenguaje)
                    : Fragmentos.buscar(documento.lenguaje, prefijo);
            for (Fragmentos.Fragmento fragmento : fragmentos) {
                String vista = fragmento.plantilla().replace("${cursor}", "│")
                        .replaceAll("\\$\\{([^}]+)}", "$1").replace("$$", "$")
                        .replace("\t", " ".repeat(documento.area.getTabSize()));
                String ayuda = "<html><b>" + Html.escapar(fragmento.descripcion()) + "</b><pre>"
                        + Html.escapar(vista)
                        + "</pre><p>Enter o Tab: insertar · Tab / Mayús+Tab: recorrer campos · Esc: terminar</p></html>";
                boolean insertarEnCursor = catalogo;
                TemplateCompletion opcion = new TemplateCompletion(this, fragmento.disparador(),
                        fragmento.disparador(), fragmento.plantilla(), "fragmento · " + fragmento.descripcion(), ayuda) {
                    @Override
                    public String getAlreadyEntered(JTextComponent componente) {
                        return insertarEnCursor ? "" : super.getAlreadyEntered(componente);
                    }
                };
                opcion.setRelevance(100);
                salida.add(opcion);
            }
            if (catalogo) {
                return salida;
            }
            boolean actual = peticion != null && vigente(peticion);
            List<Vocabulario.Opcion> opciones = actual && !locales.isEmpty() ? locales : palabras(prefijo);
            int prioridad = 80;
            for (Vocabulario.Opcion opcion : opciones) {
                if (opcion.insercion().contains("${")) {
                    // Etiquetas, atributos, propiedades y métodos: se insertan como fragmento, con el cursor donde toca.
                    String vista = opcion.insercion().replace("${cursor}", "│").replaceAll("\\$\\{([^}]+)}", "$1");
                    TemplateCompletion plantilla = new TemplateCompletion(this, opcion.titulo(), opcion.titulo(),
                            opcion.insercion(), opcion.detalle(),
                            "<html><b>" + Html.escapar(opcion.detalle()) + "</b><pre>" + Html.escapar(vista) + "</pre></html>");
                    plantilla.setRelevance(prioridad--);
                    salida.add(plantilla);
                    continue;
                }
                Palabra palabra = new Palabra(opcion);
                palabra.setRelevance(prioridad--);
                salida.add(palabra);
            }
            if (actual && ia != null) {
                Palabra palabra = new Palabra(ia);
                palabra.setRelevance(200);
                salida.add(palabra);
            }
            return salida;
        }
    }

    private final class Palabra extends BasicCompletion {
        private final Vocabulario.Opcion opcion;

        Palabra(Vocabulario.Opcion opcion) {
            super(proveedor, opcion.insercion(), opcion.detalle(),
                    "<html><b>" + Html.escapar(opcion.detalle()) + "</b><pre>" + Html.escapar(opcion.insercion()) + "</pre></html>");
            this.opcion = opcion;
        }

        @Override
        public String getInputText() {
            return opcion.titulo();
        }
    }

    final class Complecion extends AutoCompletion {
        Complecion() {
            super(proveedor);
        }

        void cerrarLista() {
            hidePopupWindow();
        }

        @Override
        public void doCompletion() {
            if (habilitado() && !editandoFragmento()) {
                super.doCompletion();
            }
        }

        @Override
        protected javax.swing.Action createAutoCompleteAction() {
            return new javax.swing.AbstractAction() {
                @Override
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    forzar();
                }
            };
        }

        @Override
        protected void insertCompletion(Completion opcion, boolean inicioParametro) {
            if (!habilitado() || editandoFragmento() || (!catalogo && dentroPalabra())) {
                return;
            }
            if (opcion instanceof Palabra palabra) {
                contarEleccion(palabra);
            }
            espera.stop();
            invalidar();
            interno = true;
            Object tabAnterior = documento.area.getInputMap().get(TAB);
            documento.area.beginAtomicEdit();
            try {
                super.insertCompletion(opcion, inicioParametro);
                if (opcion instanceof TemplateCompletion) {
                    Object tabActual = documento.area.getInputMap().get(TAB);
                    tabFragmento = java.util.Objects.equals(tabAnterior, tabActual) ? null : tabActual;
                }
            } finally {
                documento.area.endAtomicEdit();
                interno = false;
                catalogo = false;
            }
        }
    }
}
