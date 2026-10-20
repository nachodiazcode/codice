package codice.ui;

import codice.TemaInterfaz;
import codice.editor.IndiceProyecto;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.SwingConstants;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.ExpandVetoException;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeModel;

/** Cajón de archivos. Las carpetas se leen al abrirlas. */
final class BarraLateral extends JPanel {
    interface Apertura {
        void abrir(Path archivo);

        void pedirCarpeta();
    }

    private final Apertura apertura;
    private final JLabel titulo = new JLabel("Sin carpeta");
    private final JLabel vacio = new JLabel("Abre una carpeta para ver los archivos.");
    private final JTree arbol = new JTree();
    private final JButton actualizar = new JButton("Actualizar");
    private Path raiz;
    private Nodo nodoRaiz;
    private boolean ajustando;

    BarraLateral(Apertura apertura) {
        super(new BorderLayout());
        this.apertura = apertura;
        setBackground(TemaInterfaz.FONDO);
        setPreferredSize(new Dimension(248, 0));
        setMinimumSize(new Dimension(0, 0));
        titulo.setForeground(TemaInterfaz.TEXTO);
        titulo.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));
        vacio.setForeground(TemaInterfaz.TENUE);
        vacio.setBorder(BorderFactory.createEmptyBorder(16, 14, 16, 14));
        vacio.setVerticalAlignment(SwingConstants.TOP);
        actualizar.putClientProperty("JButton.buttonType", "borderless");
        actualizar.setContentAreaFilled(false);
        actualizar.setForeground(TemaInterfaz.TENUE);
        actualizar.getModel().addChangeListener(e -> actualizar.setForeground(
                actualizar.getModel().isRollover() ? TemaInterfaz.TEXTO : TemaInterfaz.TENUE));
        actualizar.setFocusable(false);
        actualizar.addActionListener(e -> {
            if (raiz == null) {
                apertura.pedirCarpeta();
            } else {
                refrescar();
            }
        });
        JPanel cabeza = new JPanel(new BorderLayout());
        cabeza.setOpaque(true);
        cabeza.setBackground(TemaInterfaz.FONDO);
        cabeza.setBorder(TemaInterfaz.lineaInferior());
        cabeza.setPreferredSize(new Dimension(0, 36));
        cabeza.add(titulo, BorderLayout.CENTER);
        cabeza.add(actualizar, BorderLayout.EAST);
        arbol.setRootVisible(false);
        arbol.setShowsRootHandles(true);
        arbol.setBackground(TemaInterfaz.FONDO);
        arbol.setCellRenderer(new Render());
        arbol.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent event) {
                Object ultimo = event.getPath().getLastPathComponent();
                if (ultimo instanceof Nodo nodo) {
                    nodo.cargar();
                }
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent event) throws ExpandVetoException {
            }
        });
        arbol.addTreeSelectionListener(e -> {
            if (ajustando) {
                return;
            }
            if (arbol.getLastSelectedPathComponent() instanceof Nodo nodo && !nodo.directorio) {
                apertura.abrir(nodo.ruta);
            }
        });
        JScrollPane scroll = new JScrollPane(arbol);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(TemaInterfaz.FONDO);
        add(cabeza, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        fijar(null);
    }

    void repintar() {
        actualizar.setForeground(TemaInterfaz.TENUE);
        setBackground(TemaInterfaz.FONDO);
        titulo.setForeground(TemaInterfaz.TEXTO);
        vacio.setForeground(TemaInterfaz.TENUE);
        arbol.setBackground(TemaInterfaz.FONDO);
        for (java.awt.Component hijo : getComponents()) {
            if (hijo instanceof JPanel panel) {
                panel.setBackground(TemaInterfaz.FONDO);
                panel.setBorder(TemaInterfaz.lineaInferior());
            }
            if (hijo instanceof javax.swing.JScrollPane scroll) {
                scroll.getViewport().setBackground(TemaInterfaz.FONDO);
            }
        }
        arbol.repaint();
    }

    void fijar(Path carpeta) {
        raiz = carpeta;
        if (vacio.getParent() == this) {
            remove(vacio);
        }
        if (carpeta == null) {
            titulo.setText("Sin carpeta");
            actualizar.setText("Abrir");
            nodoRaiz = new Nodo(null, "", true);
            arbol.setModel(modelo(nodoRaiz));
            arbol.setVisible(false);
            vacio.setText("<html><body style='width:190px'>Abre una carpeta para ver los archivos del proyecto.</body></html>");
            add(vacio, BorderLayout.SOUTH);
        } else {
            titulo.setText(recortar(carpeta.getFileName() == null ? carpeta.toString() : carpeta.getFileName().toString()));
            titulo.setToolTipText(carpeta.toString());
            actualizar.setText("Actualizar");
            arbol.setVisible(true);
            nodoRaiz = new Nodo(carpeta, carpeta.getFileName().toString(), true);
            nodoRaiz.cargar();
            arbol.setModel(modelo(nodoRaiz));
            if (nodoRaiz.hijos.isEmpty()) {
                vacio.setText("Esta carpeta está vacía.");
                add(vacio, BorderLayout.SOUTH);
            }
        }
        revalidate();
        repaint();
    }

    void refrescar() {
        Path seleccion = null;
        if (arbol.getLastSelectedPathComponent() instanceof Nodo nodo) {
            seleccion = nodo.ruta;
        }
        fijar(raiz);
        if (seleccion != null) {
            mostrar(seleccion);
        }
    }

    void mostrar(Path archivo) {
        if (nodoRaiz == null || raiz == null || archivo == null || !archivo.startsWith(raiz)) {
            return;
        }
        Path relativa = raiz.relativize(archivo);
        List<Nodo> cadena = new ArrayList<>();
        Nodo actual = nodoRaiz;
        cadena.add(actual);
        for (int i = 0; i < relativa.getNameCount(); i++) {
            actual.cargar();
            String nombre = relativa.getName(i).toString();
            Nodo siguiente = null;
            for (Nodo hijo : actual.hijos) {
                if (hijo.nombre.equals(nombre)) {
                    siguiente = hijo;
                    break;
                }
            }
            if (siguiente == null) {
                return;
            }
            actual = siguiente;
            cadena.add(actual);
        }
        TreePath camino = new TreePath(cadena.toArray());
        ajustando = true;
        arbol.expandPath(camino.getParentPath());
        arbol.setSelectionPath(camino);
        arbol.scrollPathToVisible(camino);
        ajustando = false;
    }

    private static String recortar(String texto) {
        if (texto.length() <= 28) {
            return texto;
        }
        return texto.substring(0, 27) + "…";
    }

    private static TreeModel modelo(Nodo raiz) {
        return new TreeModel() {
            @Override
            public Object getRoot() {
                return raiz;
            }

            @Override
            public Object getChild(Object parent, int index) {
                Nodo nodo = (Nodo) parent;
                nodo.cargar();
                return nodo.hijos.get(index);
            }

            @Override
            public int getChildCount(Object parent) {
                Nodo nodo = (Nodo) parent;
                nodo.cargar();
                return nodo.hijos.size();
            }

            @Override
            public boolean isLeaf(Object node) {
                return !((Nodo) node).directorio;
            }

            @Override
            public void valueForPathChanged(TreePath path, Object newValue) {
            }

            @Override
            public int getIndexOfChild(Object parent, Object child) {
                if (!(parent instanceof Nodo nodo)) {
                    return -1;
                }
                nodo.cargar();
                return nodo.hijos.indexOf(child);
            }

            @Override
            public void addTreeModelListener(javax.swing.event.TreeModelListener l) {
            }

            @Override
            public void removeTreeModelListener(javax.swing.event.TreeModelListener l) {
            }
        };
    }

    private static final class Nodo {
        final Path ruta;
        final String nombre;
        final boolean directorio;
        List<Nodo> hijos;

        Nodo(Path ruta, String nombre, boolean directorio) {
            this.ruta = ruta;
            this.nombre = nombre;
            this.directorio = directorio;
        }

        void cargar() {
            if (!directorio || hijos != null) {
                return;
            }
            hijos = new ArrayList<>();
            if (ruta == null || !Files.isDirectory(ruta)) {
                return;
            }
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(ruta)) {
                for (Path hijo : stream) {
                    String n = hijo.getFileName().toString();
                    if (Files.isDirectory(hijo)) {
                        if (IndiceProyecto.ignorarDirectorio(hijo) || Files.isSymbolicLink(hijo)) {
                            continue;
                        }
                        hijos.add(new Nodo(hijo, n, true));
                    } else if (Files.isRegularFile(hijo) && !IndiceProyecto.esBinarioPorNombre(hijo)) {
                        hijos.add(new Nodo(hijo, n, false));
                    }
                }
            } catch (IOException e) {
                hijos.clear();
            }
            hijos.sort(Comparator
                    .comparing((Nodo n) -> !n.directorio)
                    .thenComparing(n -> n.nombre, String.CASE_INSENSITIVE_ORDER));
        }

        @Override
        public String toString() {
            return nombre;
        }
    }

    private static final class Render extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel,
                                                      boolean expanded, boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            if (value instanceof Nodo nodo) {
                setIcon(nodo.directorio ? Iconos.carpeta() : Iconos.archivo(nodo.nombre));
                setText(nodo.nombre);
            }
            setOpaque(true);
            setBackgroundNonSelectionColor(TemaInterfaz.FONDO);
            setBackgroundSelectionColor(TemaInterfaz.SELECCION);
            setTextNonSelectionColor(TemaInterfaz.TEXTO);
            setTextSelectionColor(TemaInterfaz.TEXTO);
            setBorderSelectionColor(null);
            return this;
        }
    }
}
