package codice.ui;

import codice.TemaInterfaz;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.function.Supplier;
import java.util.regex.PatternSyntaxException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.Timer;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;

/** Buscador al pie del editor, en la misma franja que usa un editor de texto. */
final class BarraBusqueda extends JPanel {
    private final Supplier<Documento> activo;
    private final JTextField buscar = new JTextField(24);
    private final JTextField reemplazar = new JTextField(16);
    private final JLabel cuenta = new JLabel(" ");
    private final JToggleButton mayusculas = new JToggleButton("Aa");
    private final JToggleButton regex = new JToggleButton(".*");
    private final Timer espera;

    BarraBusqueda(Supplier<Documento> activo) {
        super(new BorderLayout());
        this.activo = activo;
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createCompoundBorder(
                TemaInterfaz.lineaSuperior(),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        buscar.putClientProperty("JTextField.placeholderText", "Buscar");
        reemplazar.putClientProperty("JTextField.placeholderText", "Reemplazar");
        cuenta.setForeground(TemaInterfaz.TENUE);
        mayusculas.setToolTipText("Coincidir mayúsculas");
        regex.setToolTipText("Expresión regular");
        mayusculas.setFocusable(false);
        regex.setFocusable(false);
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fila.setOpaque(false);
        fila.add(buscar);
        fila.add(cuenta);
        fila.add(boton("Anterior", () -> saltar(false)));
        fila.add(boton("Siguiente", () -> saltar(true)));
        fila.add(mayusculas);
        fila.add(regex);
        fila.add(reemplazar);
        fila.add(boton("Reemplazar", this::reemplazarUno));
        fila.add(boton("Todos", this::reemplazarTodos));
        fila.add(boton("Cerrar", this::ocultar));
        add(fila, BorderLayout.CENTER);
        espera = new Timer(120, e -> marcar());
        espera.setRepeats(false);
        buscar.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                espera.restart();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                espera.restart();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                espera.restart();
            }
        });
        mayusculas.addActionListener(e -> marcar());
        regex.addActionListener(e -> marcar());
        buscar.addActionListener(e -> saltar(true));
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                javax.swing.KeyStroke.getKeyStroke("ESCAPE"), "cerrar");
        getActionMap().put("cerrar", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                ocultar();
            }
        });
        setVisible(false);
    }

    void repintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(BorderFactory.createCompoundBorder(
                TemaInterfaz.lineaSuperior(),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        cuenta.setForeground(TemaInterfaz.TENUE);
    }

    void mostrar() {
        setVisible(true);
        revalidate();
        buscar.requestFocusInWindow();
        buscar.selectAll();
        marcar();
    }

    void ocultar() {
        Documento documento = activo.get();
        if (documento != null) {
            documento.area.clearMarkAllHighlights();
        }
        setVisible(false);
        if (documento != null) {
            documento.area.requestFocusInWindow();
        }
    }

    void refrescar() {
        if (isVisible()) {
            marcar();
        }
    }

    private void marcar() {
        Documento documento = activo.get();
        if (documento == null) {
            cuenta.setText(" ");
            return;
        }
        String texto = buscar.getText();
        if (texto.isEmpty()) {
            documento.area.clearMarkAllHighlights();
            cuenta.setText(" ");
            return;
        }
        try {
            int total = SearchEngine.markAll(documento.area, contexto(texto, true)).getMarkedCount();
            cuenta.setText(total == 1 ? "1" : total + "");
            cuenta.setForeground(TemaInterfaz.TENUE);
        } catch (PatternSyntaxException e) {
            cuenta.setText("regex");
            cuenta.setForeground(TemaInterfaz.PELIGRO);
        }
    }

    private void saltar(boolean adelante) {
        Documento documento = activo.get();
        if (documento == null || buscar.getText().isEmpty()) {
            return;
        }
        try {
            SearchEngine.find(documento.area, contexto(buscar.getText(), adelante));
        } catch (PatternSyntaxException e) {
            cuenta.setText("regex");
        }
    }

    private void reemplazarUno() {
        Documento documento = activo.get();
        if (documento == null || buscar.getText().isEmpty()) {
            return;
        }
        try {
            SearchContext ctx = contexto(buscar.getText(), true);
            ctx.setReplaceWith(reemplazar.getText());
            SearchEngine.replace(documento.area, ctx);
            marcar();
        } catch (PatternSyntaxException e) {
            cuenta.setText("regex");
        }
    }

    private void reemplazarTodos() {
        Documento documento = activo.get();
        if (documento == null || buscar.getText().isEmpty()) {
            return;
        }
        try {
            SearchContext ctx = contexto(buscar.getText(), true);
            ctx.setReplaceWith(reemplazar.getText());
            int n = SearchEngine.replaceAll(documento.area, ctx).getCount();
            cuenta.setText(n + "");
            marcar();
        } catch (PatternSyntaxException e) {
            cuenta.setText("regex");
        }
    }

    private SearchContext contexto(String texto, boolean adelante) {
        SearchContext ctx = new SearchContext();
        ctx.setSearchFor(texto);
        ctx.setMatchCase(mayusculas.isSelected());
        ctx.setRegularExpression(regex.isSelected());
        ctx.setSearchForward(adelante);
        ctx.setWholeWord(false);
        return ctx;
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setFocusable(false);
        boton.addActionListener(e -> accion.run());
        return boton;
    }
}
