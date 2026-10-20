package codice.ui;

import codice.Ajustes;
import codice.TemaInterfaz;
import codice.editor.Lenguaje;
import codice.ia.Completar;
import codice.profe.Profe;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.Timer;

/** Franja inferior. Enseña el paso que falta y responde una pregunta. */
final class PanelProfe extends JPanel {
    private final Ajustes ajustes;
    private final JLabel titulo = new JLabel("Profe");
    private final JLabel marca = new JLabel(" ");
    private final JTextArea cuerpo = new JTextArea();
    private final JTextField pregunta = new JTextField();
    private final JButton anterior = boton("Anterior", this::anterior);
    private final JButton siguiente = boton("Siguiente", this::siguiente);
    private final JButton alCodigo = boton("A tu código", this::volverAlCodigo);
    private final Timer espera;
    private Lenguaje lenguaje = Lenguaje.TEXTO;
    private String texto = "";
    private Profe.Clase actual = Profe.mirar(Lenguaje.TEXTO, "");
    private Profe.Clase enVivo = actual;
    private boolean anclado;
    private int anclaEn;
    private boolean cargandoIa;
    private int generacionIa;

    PanelProfe(Ajustes ajustes) {
        super(new BorderLayout());
        this.ajustes = ajustes;
        setOpaque(true);
        setBackground(TemaInterfaz.FONDO);
        setBorder(TemaInterfaz.lineaSuperior());
        setPreferredSize(new Dimension(0, 176));
        setMinimumSize(new Dimension(0, 120));

        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD));
        titulo.setForeground(TemaInterfaz.ACENTO);
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));
        marca.setForeground(TemaInterfaz.TENUE);

        JPanel cabeza = new JPanel(new BorderLayout());
        cabeza.setOpaque(true);
        cabeza.setBackground(TemaInterfaz.FONDO);
        cabeza.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 6));
        cabeza.add(titulo, BorderLayout.WEST);
        JPanel pasos = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        pasos.setOpaque(false);
        alCodigo.setVisible(false);
        pasos.add(marca);
        pasos.add(alCodigo);
        pasos.add(anterior);
        pasos.add(siguiente);
        cabeza.add(pasos, BorderLayout.EAST);

        cuerpo.setEditable(false);
        cuerpo.setLineWrap(true);
        cuerpo.setWrapStyleWord(true);
        cuerpo.setFont(TemaInterfaz.fuenteMono(13));
        cuerpo.setBackground(TemaInterfaz.EDITOR);
        cuerpo.setForeground(TemaInterfaz.TEXTO);
        cuerpo.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        JScrollPane scroll = new JScrollPane(cuerpo);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(TemaInterfaz.EDITOR);

        pregunta.putClientProperty("JTextField.placeholderText", "Pregúntale al profe");
        pregunta.setFont(TemaInterfaz.fuenteMono(13));
        pregunta.addActionListener(e -> preguntar());
        JPanel pie = new JPanel(new BorderLayout(6, 0));
        pie.setOpaque(true);
        pie.setBackground(TemaInterfaz.FONDO);
        pie.setBorder(BorderFactory.createEmptyBorder(0, 10, 8, 8));
        pie.add(pregunta, BorderLayout.CENTER);
        pie.add(boton("Preguntar", this::preguntar), BorderLayout.EAST);

        add(cabeza, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(pie, BorderLayout.SOUTH);
        mostrar(actual);

        espera = new Timer(280, e -> aplicarMirada());
        espera.setRepeats(false);
        setVisible(ajustes.profe());
    }

    void seguir(Documento documento) {
        if (documento == null) {
            lenguaje = Lenguaje.TEXTO;
            texto = "";
        } else {
            lenguaje = documento.lenguaje == null ? Lenguaje.TEXTO : documento.lenguaje;
            texto = documento.area.getText();
        }
        espera.restart();
    }

    void repintar() {
        setBackground(TemaInterfaz.FONDO);
        setBorder(TemaInterfaz.lineaSuperior());
        titulo.setForeground(TemaInterfaz.ACENTO);
        marca.setForeground(TemaInterfaz.TENUE);
        cuerpo.setFont(TemaInterfaz.fuenteMono(13));
        cuerpo.setBackground(TemaInterfaz.EDITOR);
        cuerpo.setForeground(TemaInterfaz.TEXTO);
        pregunta.setFont(TemaInterfaz.fuenteMono(13));
        for (java.awt.Component hijo : getComponents()) {
            if (hijo instanceof JPanel panel) {
                panel.setBackground(TemaInterfaz.FONDO);
            }
            if (hijo instanceof JScrollPane scroll) {
                scroll.getViewport().setBackground(TemaInterfaz.EDITOR);
            }
        }
    }

    private void aplicarMirada() {
        if (cargandoIa) {
            return;
        }
        Profe.Clase clase = Profe.mirar(lenguaje, texto);
        enVivo = clase;
        if (anclado && actual != null && actual.id().equals(clase.id())) {
            if (clase.indice() > anclaEn) {
                anclado = false;
                mostrar(clase);
                return;
            }
            refrescarMarca();
            return;
        }
        anclado = false;
        mostrar(clase);
    }

    private void anterior() {
        if (actual == null || actual.indice() <= 0) {
            return;
        }
        anclar();
        mostrar(Profe.en(actual.id(), actual.indice() - 1));
    }

    private void siguiente() {
        if (actual == null || actual.indice() >= actual.total() - 1) {
            return;
        }
        anclar();
        mostrar(Profe.en(actual.id(), actual.indice() + 1));
    }

    private void volverAlCodigo() {
        anclado = false;
        aplicarMirada();
    }

    private void anclar() {
        anclado = true;
        anclaEn = enVivo == null ? 0 : enVivo.indice();
    }

    private void preguntar() {
        String q = pregunta.getText().trim();
        if (q.isBlank()) {
            return;
        }
        Profe.Clase local = Profe.responder(q, lenguaje);
        if (local != null) {
            anclar();
            mostrar(local);
            pregunta.setText("");
            return;
        }
        String clave = ajustes.claveIa();
        if (clave.isBlank()) {
            clave = Completar.claveDisponible();
        }
        if (clave.isBlank()) {
            anclar();
            mostrar(Profe.sinClave());
            return;
        }
        int gen = ++generacionIa;
        cargandoIa = true;
        cuerpo.setText("Déjame pensarlo un momento.");
        cuerpo.setCaretPosition(0);
        String nombre = lenguaje.nombre;
        String codigo = texto;
        String claveFinal = clave;
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return Completar.ensenar(claveFinal, nombre, q, codigo);
            }

            @Override
            protected void done() {
                if (gen != generacionIa) {
                    return;
                }
                cargandoIa = false;
                try {
                    anclar();
                    mostrar(Profe.desdeIa(get()));
                    pregunta.setText("");
                } catch (Exception e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    String mensaje = causa.getMessage();
                    if (mensaje == null || mensaje.isBlank()) {
                        mensaje = "No pude consultar la IA. La clase del taller sigue disponible.";
                    }
                    anclar();
                    mostrar(Profe.desdeIa(mensaje));
                }
            }
        }.execute();
    }

    private void mostrar(Profe.Clase clase) {
        actual = clase;
        titulo.setText("Profe  ·  " + clase.titulo());
        String voz = clase.voz() == null ? "" : clase.voz();
        if (clase.ejemplo() != null && !clase.ejemplo().isBlank()) {
            voz = voz + "\n\n" + clase.ejemplo();
        }
        cuerpo.setText(voz);
        cuerpo.setCaretPosition(0);
        anterior.setEnabled(clase.indice() > 0);
        siguiente.setEnabled(clase.indice() < clase.total() - 1);
        refrescarMarca();
    }

    private void refrescarMarca() {
        if (actual == null) {
            marca.setText(" ");
            alCodigo.setVisible(false);
            return;
        }
        String textoMarca = actual.lista() ? "Clase lista" : actual.total() <= 1
                ? "Consejo" : "Paso " + (actual.indice() + 1) + " de " + actual.total();
        if (anclado && enVivo != null && enVivo.total() > 1 && actual.indice() != enVivo.indice()) {
            int toca = Math.min(enVivo.indice() + 1, enVivo.total());
            textoMarca = textoMarca + "  ·  tu código va en el " + toca;
        }
        marca.setText(textoMarca);
        alCodigo.setVisible(anclado);
    }

    private static JButton boton(String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "borderless");
        boton.setFocusable(false);
        boton.addActionListener(e -> accion.run());
        return boton;
    }
}
