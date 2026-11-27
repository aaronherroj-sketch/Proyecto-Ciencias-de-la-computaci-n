package minidb.interfaz;

import minidb.modelo.Campo;
import minidb.modelo.Registro;
import minidb.modelo.Tabla;
import minidb.motor.EjecutorScript;
import minidb.motor.GestorBD;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.*;
import javax.swing.SwingUtilities;

/** Interfaz de consola interactiva para administrar la base de datos. */
public class Consola {
    private final GestorBD gestor;
    private final Scanner teclado = new Scanner(System.in);

    public Consola(GestorBD gestor) { this.gestor = gestor; }

    /** Muestra el menú principal inmediatamente y atiende las opciones hasta salir. */
    public void iniciar() {
        System.out.println("\n===============================================");
        System.out.println("       MINIDB - GESTOR DE BASES DE DATOS");
        System.out.println("===============================================");
        boolean continuar = true;
        while (continuar) {
            mostrarMenu();
            String opcion = leer("Seleccione una opción: ");
            try {
                switch (opcion) {
                    case "1": crearTabla(); break;
                    case "2": listarTablas(); break;
                    case "3": insertar(); break;
                    case "4": consultar(); break;
                    case "5": actualizar(); break;
                    case "6": eliminarRegistro(); break;
                    case "7": eliminarTabla(); break;
                    case "8": consultarRango(); break;
                    case "9": mostrarAVL(); break;
                    case "10": importarScript(); break;
                    case "11": consultarCondicion(); break;
                    case "12": actualizarPorCondicion(); break;
                    case "13": eliminarPorCondicion(); break;
                    case "14": abrirInterfazGrafica(); break;
                    case "0": continuar = false; System.out.println("\nPrograma finalizado. ¡Hasta pronto!"); break;
                    default: System.out.println("Opción no válida. Intente nuevamente.");
                }
            } catch (Exception ex) {
                System.out.println("\nNo se pudo completar la operación: " + ex.getMessage());
            }
            if (continuar) pausa();
        }
    }

    private void mostrarMenu() {
        System.out.println("\n--------------- MENÚ PRINCIPAL ---------------");
        System.out.println(" 1. Crear tabla");
        System.out.println(" 2. Mostrar tablas");
        System.out.println(" 3. Insertar registro");
        System.out.println(" 4. Consultar registros (todos / por ID / por campo)");
        System.out.println(" 5. Actualizar registro por ID");
        System.out.println(" 6. Eliminar registro por ID");
        System.out.println(" 7. Eliminar tabla");
        System.out.println(" 8. Consultar rango");
        System.out.println(" 9. Mostrar árbol AVL");
        System.out.println("10. Importar script SQL");
        System.out.println("11. Filtrar por condición (=, !=, >, >=, <, <=, BETWEEN)");
        System.out.println("12. Actualizar registros por condición");
        System.out.println("13. Eliminar registros por condición");
        System.out.println("14. Abrir interfaz gráfica");
        System.out.println(" 0. Salir");
        System.out.println("----------------------------------------------");
    }

    /** Abre la interfaz gráfica utilizando la misma instancia del gestor. */
    private void abrirInterfazGrafica() {
        SwingUtilities.invokeLater(() -> {
            try {
                javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { }
            new VentanaPrincipal(gestor).setVisible(true);
        });
        System.out.println("Interfaz gráfica abierta. La consola seguirá disponible.");
    }

    private void crearTabla() throws IOException {
        String nombre = leer("Nombre de la tabla: ");
        String esquema = leer("Columnas (ejemplo: id:INT, nombre:TEXT, edad:INT): ");
        gestor.crearTabla(nombre, esquema);
        System.out.println("Tabla creada correctamente.");
    }

    private void listarTablas() {
        List<String> tablas = gestor.listarTablas();
        if (tablas.isEmpty()) System.out.println("No hay tablas creadas.");
        else { System.out.println("Tablas disponibles:"); for (String t : tablas) System.out.println(" - " + t); }
    }

    private void insertar() throws IOException {
        Tabla tabla = seleccionarTabla();
        Map<String,String> valores = new LinkedHashMap<>();
        for (Campo c : tabla.getCampos()) valores.put(c.getNombre(), leer(c.getNombre() + " (" + c.getTipo() + "): "));
        gestor.insertar(tabla.getNombre(), valores);
        System.out.println("Registro insertado correctamente.");
    }

    private void consultar() {
        Tabla tabla = seleccionarTabla();
        System.out.println("1. Mostrar todos\n2. Buscar por ID\n3. Buscar por campo y valor");
        String op = leer("Tipo de consulta: ");
        List<Registro> resultados;
        if (op.equals("1")) resultados = gestor.listar(tabla.getNombre());
        else if (op.equals("2")) {
            Registro r = gestor.buscar(tabla.getNombre(), leerEntero("ID: "));
            resultados = r == null ? Collections.emptyList() : Collections.singletonList(r);
        } else if (op.equals("3")) {
            String campo = leer("Nombre del campo: ");
            String valor = leer("Valor exacto: ");
            resultados = gestor.buscarPorCampo(tabla.getNombre(), campo, valor);
        } else { System.out.println("Tipo de consulta no válido."); return; }
        imprimirRegistros(tabla, resultados);
    }

    private void actualizar() throws IOException {
        Tabla tabla = seleccionarTabla();
        int id = leerEntero("ID del registro que desea actualizar: ");
        Registro anterior = gestor.buscar(tabla.getNombre(), id);
        if (anterior == null) { System.out.println("No existe un registro con ese ID."); return; }
        System.out.println("Deje vacío un campo para conservar su valor actual.");
        Map<String,String> cambios = new LinkedHashMap<>();
        for (Campo c : tabla.getCampos()) {
            if (c.getNombre().equals("id")) continue;
            String v = leer(c.getNombre() + " [actual: " + anterior.obtener(c.getNombre()) + "]: ");
            if (!v.isEmpty()) cambios.put(c.getNombre(), v);
        }
        if (cambios.isEmpty()) { System.out.println("No se indicaron cambios."); return; }
        gestor.actualizar(tabla.getNombre(), id, cambios);
        System.out.println("Registro actualizado correctamente.");
    }

    private void eliminarRegistro() throws IOException {
        Tabla tabla = seleccionarTabla();
        int id = leerEntero("ID del registro que desea eliminar: ");
        if (gestor.buscar(tabla.getNombre(), id) == null) { System.out.println("No existe un registro con ese ID."); return; }
        if (confirmar("¿Está seguro de eliminar el registro? (s/n): ")) {
            gestor.eliminar(tabla.getNombre(), id); System.out.println("Registro eliminado.");
        } else System.out.println("Operación cancelada.");
    }

    private void eliminarTabla() throws IOException {
        String nombre = seleccionarTabla().getNombre();
        if (confirmar("¿Está seguro de eliminar toda la tabla '" + nombre + "'? (s/n): ")) {
            gestor.borrarTabla(nombre); System.out.println("Tabla eliminada.");
        } else System.out.println("Operación cancelada.");
    }

    private void consultarRango() {
        Tabla tabla = seleccionarTabla();
        String campo = leer("Campo para consultar el rango: ");
        String desde = leer("Valor mínimo (incluido): ");
        String hasta = leer("Valor máximo (incluido): ");
        imprimirRegistros(tabla, gestor.rangoPorCampo(tabla.getNombre(), campo, desde, hasta));
    }

    private void mostrarAVL() {
        Tabla tabla = seleccionarTabla();
        System.out.println("\nÁRBOL AVL - " + tabla.getNombre());
        System.out.println(gestor.verAVL(tabla.getNombre()));
    }

    private void consultarCondicion() {
        Tabla tabla = seleccionarTabla();
        String campo = leer("Campo: ");
        String operador = leer("Operador (=, !=, >, >=, <, <=, BETWEEN): ").toUpperCase(Locale.ROOT);
        String valor1 = leer("Valor: ");
        String valor2 = operador.equals("BETWEEN") ? leer("Segundo valor: ") : null;
        imprimirRegistros(tabla, gestor.buscarPorCondicion(tabla.getNombre(), campo, operador, valor1, valor2));
    }

    private void actualizarPorCondicion() throws IOException {
        Tabla tabla = seleccionarTabla();
        String campoCondicion = leer("Campo para identificar registros: ");
        String operador = leer("Operador (=, !=, >, >=, <, <=, BETWEEN): ").toUpperCase(Locale.ROOT);
        String valor1 = leer("Valor de comparación: ");
        String valor2 = operador.equals("BETWEEN") ? leer("Segundo valor: ") : null;
        String campoCambio = leer("Campo que desea modificar (no puede ser id): ");
        String nuevoValor = leer("Nuevo valor: ");
        Map<String,String> cambios = new LinkedHashMap<>();
        cambios.put(campoCambio, nuevoValor);
        int cantidad = gestor.actualizarPorCondicion(tabla.getNombre(), campoCondicion, operador, valor1, valor2, cambios);
        System.out.println("Registros actualizados: " + cantidad);
    }

    private void eliminarPorCondicion() throws IOException {
        Tabla tabla = seleccionarTabla();
        String campo = leer("Campo para identificar registros: ");
        String operador = leer("Operador (=, !=, >, >=, <, <=, BETWEEN): ").toUpperCase(Locale.ROOT);
        String valor1 = leer("Valor de comparación: ");
        String valor2 = operador.equals("BETWEEN") ? leer("Segundo valor: ") : null;
        int encontrados = gestor.buscarPorCondicion(tabla.getNombre(), campo, operador, valor1, valor2).size();
        if (encontrados == 0) { System.out.println("No hay registros que cumplan la condición."); return; }
        if (confirmar("Se eliminarán " + encontrados + " registro(s). ¿Continuar? (s/n): ")) {
            int cantidad = gestor.eliminarPorCondicion(tabla.getNombre(), campo, operador, valor1, valor2);
            System.out.println("Registros eliminados: " + cantidad);
        } else System.out.println("Operación cancelada.");
    }

    private void importarScript() throws IOException {
        String ruta = leer("Ruta completa del archivo .sql: ").trim();
        List<String> resultados = new EjecutorScript(gestor).ejecutarArchivo(Paths.get(ruta));
        System.out.println("Script ejecutado. Resultados:");
        for (String r : resultados) System.out.println(" - " + r);
    }

    private Tabla seleccionarTabla() {
        List<String> nombres = gestor.listarTablas();
        if (nombres.isEmpty()) throw new IllegalArgumentException("Primero debe crear o importar una tabla.");
        System.out.println("Tablas disponibles: " + String.join(", ", nombres));
        return gestor.obtenerTabla(leer("Nombre de la tabla: "));
    }

    private void imprimirRegistros(Tabla tabla, List<Registro> registros) {
        if (registros.isEmpty()) { System.out.println("La consulta no produjo resultados."); return; }
        for (Campo c : tabla.getCampos()) System.out.printf("%-18s", c.getNombre());
        System.out.println();
        for (int i = 0; i < tabla.getCampos().size(); i++) System.out.print("------------------");
        System.out.println();
        for (Registro r : registros) {
            for (Campo c : tabla.getCampos()) System.out.printf("%-18s", String.valueOf(r.obtener(c.getNombre())));
            System.out.println();
        }
        System.out.println("Total: " + registros.size() + " registro(s).");
    }

    private String leer(String mensaje) { System.out.print(mensaje); return teclado.nextLine().trim(); }
    private int leerEntero(String mensaje) {
        while (true) { try { return Integer.parseInt(leer(mensaje)); }
            catch (NumberFormatException ex) { System.out.println("Ingrese un número entero válido."); } }
    }
    private boolean confirmar(String mensaje) { return leer(mensaje).equalsIgnoreCase("s"); }
    private void pausa() { System.out.print("\nPresione ENTER para volver al menú..."); if (teclado.hasNextLine()) teclado.nextLine(); }
}
