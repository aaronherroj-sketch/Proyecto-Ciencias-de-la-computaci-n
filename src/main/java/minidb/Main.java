package minidb;

import minidb.interfaz.Consola;
import minidb.interfaz.Repl;
import minidb.interfaz.VentanaPrincipal;
import minidb.motor.GestorBD;
import javax.swing.*;
import java.io.IOException;

/** Punto de entrada: GUI por defecto (--gui); REPL de comandos con --console (o --repl); menú numérico con --menu. */
public class Main {
    public static void main(String[] args) {
        GestorBD gestor = new GestorBD();
        try {
            gestor.cargar();
        } catch (IOException ex) {
            System.err.println("No fue posible recuperar la base de datos. Para proteger tus datos, " +
                    "el programa no continuará ni sobrescribirá el CSV.\nDetalle: " + ex.getMessage());
            return;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("--gui")) {
            SwingUtilities.invokeLater(() -> {
                try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
                catch (Exception ignored) { }
                new VentanaPrincipal(gestor).setVisible(true);
            });
        } else if (args[0].equalsIgnoreCase("--console") || args[0].equalsIgnoreCase("--repl")) {
            new Repl(gestor).iniciar();
        } else if (args[0].equalsIgnoreCase("--menu")) {
            new Consola(gestor).iniciar();
        } else {
            System.out.println("Argumento no reconocido. Use --gui, --console (REPL) o --menu.");
        }
    }
}
