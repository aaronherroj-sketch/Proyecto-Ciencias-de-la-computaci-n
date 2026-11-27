package minidb.interfaz;

import minidb.motor.GestorBD;
import javax.swing.*;
import java.awt.*;

/** Ventana independiente para inspeccionar la estructura del índice AVL. */
public class PanelArbolAVL extends JFrame {
    public PanelArbolAVL(JFrame padre, GestorBD gestor, String tabla) {
        super("Visualización del árbol AVL — " + tabla);
        setSize(560, 480); setLocationRelativeTo(padre);
        JTextArea area = new JTextArea(gestor.verAVL(tabla));
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
        area.setMargin(new Insets(12,12,12,12));
        add(new JLabel("Clave primaria (id) · altura · factor de equilibrio", SwingConstants.CENTER), BorderLayout.NORTH);
        add(new JScrollPane(area), BorderLayout.CENTER);
    }
}