package minidb.interfaz;

import minidb.modelo.*;
import minidb.motor.GestorBD;
import minidb.motor.MotorCRUD;
import minidb.motor.EjecutorScript;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.util.*;

/** Interfaz gráfica completa para administrar tablas, registros y consultas. */
public class VentanaPrincipal extends JFrame {
    private final GestorBD gestor;
    private final MotorCRUD crud;
    private final JComboBox<String> selectorTablas = new JComboBox<>();
    private final DefaultTableModel modelo = new DefaultTableModel();
    private final JTable tablaDatos = new JTable(modelo);
    private final JTextArea mensajes = new JTextArea(6, 30);
    private final JLabel estado = new JLabel("Listo.");

    public VentanaPrincipal(GestorBD gestor) {
        super("MiniDB_AVL — Gestor de bases de datos");
        this.gestor = gestor;
        this.crud = new MotorCRUD(gestor);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1250, 760);
        setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));
        add(crearBarraHerramientas(), BorderLayout.NORTH);
        add(crearPanelTabla(), BorderLayout.CENTER);
        add(crearPanelMensajes(), BorderLayout.SOUTH);
        actualizarSelector();
        if (selectorTablas.getItemCount() > 0) cargarRegistros();
    }

    private JComponent crearBarraHerramientas() {
        JPanel contenedor = new JPanel(new GridLayout(0, 1, 3, 3));
        JPanel primera = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel segunda = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel tercera = new JPanel(new FlowLayout(FlowLayout.LEFT));
        primera.add(new JLabel("Tabla:"));
        primera.add(selectorTablas);
        agregarBoton(primera, "Crear tabla", this::crearTabla);
        agregarBoton(primera, "Eliminar tabla", this::eliminarTabla);
        agregarBoton(primera, "Insertar registro", this::insertar);
        agregarBoton(primera, "Actualizar seleccionado", this::actualizarSeleccionado);
        agregarBoton(primera, "Eliminar seleccionado", this::eliminarSeleccionado);
        agregarBoton(segunda, "Buscar ID", this::buscarPorId);
        agregarBoton(segunda, "Buscar por campo", this::buscarPorCampo);
        agregarBoton(segunda, "Filtrar", this::filtrarCondicion);
        agregarBoton(segunda, "Rango por campo", this::consultarRango);
        agregarBoton(segunda, "Actualizar por condición", this::actualizarPorCondicion);
        agregarBoton(segunda, "Eliminar por condición", this::eliminarPorCondicion);
        agregarBoton(segunda, "Ver todos", this::cargarRegistros);
        agregarBoton(segunda, "Ver esquema", this::verEsquema);
        agregarBoton(tercera, "Importar script SQL", this::importarScript);
        agregarBoton(tercera, "Visualizar AVL", this::visualizarAVL);
        selectorTablas.addActionListener(e -> cargarRegistros());
        contenedor.add(primera);
        contenedor.add(segunda);
        contenedor.add(tercera);
        return contenedor;
    }

    private void agregarBoton(JPanel panel, String texto, Runnable accion) {
        JButton boton = new JButton(texto);
        boton.addActionListener(e -> accion.run());
        panel.add(boton);
    }

    private JComponent crearPanelTabla() {
        tablaDatos.setFillsViewportHeight(true);
        tablaDatos.setAutoCreateRowSorter(true);
        tablaDatos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        panel.add(new JLabel("Registros de la tabla seleccionada (selecciona una fila para actualizar o eliminar)"), BorderLayout.NORTH);
        panel.add(new JScrollPane(tablaDatos), BorderLayout.CENTER);
        return panel;
    }

    private JComponent crearPanelMensajes() {
        mensajes.setEditable(false);
        mensajes.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Mensajes del sistema"));
        panel.add(new JScrollPane(mensajes), BorderLayout.CENTER);
        panel.add(estado, BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(1100, 130));
        return panel;
    }

    private String nombreTabla() {
        Object seleccionado = selectorTablas.getSelectedItem();
        if (seleccionado == null) throw new IllegalArgumentException("Primero crea o selecciona una tabla.");
        return seleccionado.toString();
    }

    private void mensaje(String texto) {
        mensajes.append(texto + "\n");
        mensajes.setCaretPosition(mensajes.getDocument().getLength());
        estado.setText(texto);
    }

    private void mostrarError(Exception ex) {
        String detalle = ex.getMessage() == null ? ex.toString() : ex.getMessage();
        JOptionPane.showMessageDialog(this, detalle, "Error", JOptionPane.ERROR_MESSAGE);
        mensaje("ERROR: " + detalle);
    }

    private void actualizarSelector() {
        String anterior = (String) selectorTablas.getSelectedItem();
        selectorTablas.removeAllItems();
        boolean conserva = false;
        for (String nombre : gestor.listarTablas()) {
            selectorTablas.addItem(nombre);
            if (nombre.equals(anterior)) conserva = true;
        }
        if (conserva) selectorTablas.setSelectedItem(anterior);
        else if (selectorTablas.getItemCount() > 0) selectorTablas.setSelectedIndex(0);
    }

    private void cargarRegistros() {
        modelo.setRowCount(0);
        modelo.setColumnCount(0);
        Object seleccionado = selectorTablas.getSelectedItem();
        if (seleccionado == null) return;
        try {
            Tabla tabla = gestor.obtenerTabla(seleccionado.toString());
            for (Campo campo : tabla.getCampos()) modelo.addColumn(campo.getNombre() + " (" + campo.getTipo() + ")");
            mostrarRegistros(tabla, crud.seleccionarTodos(tabla.getNombre()));
            mensaje("Tabla '" + tabla.getNombre() + "': " + modelo.getRowCount() + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void mostrarRegistros(Tabla tabla, java.util.List<Registro> registros) {
        modelo.setRowCount(0);
        for (Registro registro : registros) {
            Object[] fila = new Object[tabla.getCampos().size()];
            for (int i = 0; i < tabla.getCampos().size(); i++)
                fila[i] = registro.obtener(tabla.getCampos().get(i).getNombre());
            modelo.addRow(fila);
        }
    }

    private void crearTabla() {
        JTextField nombre = new JTextField("estudiantes");
        JTextField esquema = new JTextField("id:INT, nombre:TEXT, edad:INT, promedio:REAL, activo:BOOLEAN");
        JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
        panel.add(new JLabel("Nombre de la tabla:")); panel.add(nombre);
        panel.add(new JLabel("Columnas (nombre:TIPO), separadas por coma. La primera debe ser id:INT:"));
        panel.add(esquema);
        if (JOptionPane.showConfirmDialog(this, panel, "Crear tabla", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            gestor.crearTabla(nombre.getText().trim(), esquema.getText());
            actualizarSelector();
            selectorTablas.setSelectedItem(nombre.getText().trim().toLowerCase(Locale.ROOT));
            cargarRegistros();
            mensaje("Tabla creada correctamente.");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void eliminarTabla() {
        try {
            String nombre = nombreTabla();
            int opcion = JOptionPane.showConfirmDialog(this,
                    "¿Eliminar la tabla '" + nombre + "' y todos sus registros? Esta acción no se puede deshacer.",
                    "Confirmar eliminación de tabla", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (opcion != JOptionPane.YES_OPTION) return;
            gestor.borrarTabla(nombre);
            actualizarSelector();
            cargarRegistros();
            mensaje("Tabla '" + nombre + "' y sus registros eliminados.");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void dialogoRegistro(boolean edicion, int idOriginal) {
        Tabla tabla = gestor.obtenerTabla(nombreTabla());
        Registro anterior = edicion ? tabla.obtener(idOriginal) : null;
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        Map<String, JTextField> entradas = new LinkedHashMap<>();
        for (Campo campo : tabla.getCampos()) {
            panel.add(new JLabel(campo.getNombre() + " (" + campo.getTipo() + ")"));
            JTextField entrada = new JTextField(anterior == null ? "" : String.valueOf(anterior.obtener(campo.getNombre())));
            entradas.put(campo.getNombre(), entrada); panel.add(entrada);
        }
        int opcion = JOptionPane.showConfirmDialog(this, new JScrollPane(panel),
                edicion ? "Actualizar registro" : "Insertar registro", JOptionPane.OK_CANCEL_OPTION);
        if (opcion != JOptionPane.OK_OPTION) return;
        try {
            Map<String, String> datos = new LinkedHashMap<>();
            entradas.forEach((k, v) -> datos.put(k, v.getText()));
            if (edicion) crud.actualizar(tabla.getNombre(), idOriginal, datos);
            else crud.insertar(tabla.getNombre(), datos);
            cargarRegistros();
            mensaje(edicion ? "Registro actualizado." : "Registro insertado.");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void insertar() { try { nombreTabla(); dialogoRegistro(false, -1); } catch (Exception ex) { mostrarError(ex); } }

    private int idSeleccionado() {
        int fila = tablaDatos.getSelectedRow();
        if (fila < 0) throw new IllegalArgumentException("Selecciona primero un registro.");
        return Integer.parseInt(modelo.getValueAt(tablaDatos.convertRowIndexToModel(fila), 0).toString());
    }

    private void actualizarSeleccionado() {
        try { dialogoRegistro(true, idSeleccionado()); } catch (Exception ex) { mostrarError(ex); }
    }

    private void eliminarSeleccionado() {
        try {
            int id = idSeleccionado();
            if (JOptionPane.showConfirmDialog(this, "¿Eliminar el registro con ID " + id + "?", "Confirmar",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            crud.eliminar(nombreTabla(), id);
            cargarRegistros();
            mensaje("Registro eliminado: " + id);
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void buscarPorId() {
        JTextField entrada = new JTextField();
        if (JOptionPane.showConfirmDialog(this, new Object[]{"ID que deseas buscar:", entrada},
                "Buscar por ID", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        try {
            int id = Integer.parseInt(entrada.getText().trim());
            Registro registro = crud.buscar(nombreTabla(), id);
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            if (registro == null) { mostrarRegistros(tabla, Collections.emptyList()); mensaje("No se encontró el ID " + id); return; }
            mostrarRegistros(tabla, Collections.singletonList(registro));
            mensaje("Búsqueda por ID completada: 1 registro.");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private String[] nombresCampos(Tabla tabla) {
        String[] nombres = new String[tabla.getCampos().size()];
        for (int i = 0; i < nombres.length; i++) nombres[i] = tabla.getCampos().get(i).getNombre();
        return nombres;
    }

    private Condicion solicitarCondicion(String titulo, boolean soloIgualdad) {
        Tabla tabla = gestor.obtenerTabla(nombreTabla());
        JComboBox<String> campo = new JComboBox<>(nombresCampos(tabla));
        String[] operadores = soloIgualdad ? new String[]{"="} : new String[]{"=", "!=", ">", ">=", "<", "<=", "BETWEEN"};
        JComboBox<String> operador = new JComboBox<>(operadores);
        JTextField valor1 = new JTextField();
        JTextField valor2 = new JTextField();
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel("Campo:")); panel.add(campo);
        panel.add(new JLabel("Operador:")); panel.add(operador);
        panel.add(new JLabel("Valor:")); panel.add(valor1);
        panel.add(new JLabel("Segundo valor (solo BETWEEN):")); panel.add(valor2);
        int opcion = JOptionPane.showConfirmDialog(this, panel, titulo, JOptionPane.OK_CANCEL_OPTION);
        if (opcion != JOptionPane.OK_OPTION) return null;
        return new Condicion(campo.getSelectedItem().toString(), operador.getSelectedItem().toString(),
                valor1.getText(), valor2.getText());
    }

    private void buscarPorCampo() {
        try {
            Condicion c = solicitarCondicion("Buscar por campo (igualdad)", true);
            if (c == null) return;
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            java.util.List<Registro> resultado = gestor.buscarPorCondicion(tabla.getNombre(), c.campo, c.operador, c.valor1, null);
            mostrarRegistros(tabla, resultado);
            mensaje("Búsqueda por " + c.campo + ": " + resultado.size() + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void filtrarCondicion() {
        try {
            Condicion c = solicitarCondicion("Filtrar registros", false);
            if (c == null) return;
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            java.util.List<Registro> resultado = gestor.buscarPorCondicion(tabla.getNombre(), c.campo, c.operador, c.valor1,
                    c.operador.equals("BETWEEN") ? c.valor2 : null);
            mostrarRegistros(tabla, resultado);
            mensaje("Filtro aplicado: " + resultado.size() + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void consultarRango() {
        try {
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            JComboBox<String> campo = new JComboBox<>(nombresCampos(tabla));
            JTextField desde = new JTextField();
            JTextField hasta = new JTextField();
            JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
            panel.add(new JLabel("Campo:")); panel.add(campo);
            panel.add(new JLabel("Desde (incluido):")); panel.add(desde);
            panel.add(new JLabel("Hasta (incluido):")); panel.add(hasta);
            if (JOptionPane.showConfirmDialog(this, panel, "Consultar rango", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            java.util.List<Registro> resultado = gestor.rangoPorCampo(tabla.getNombre(), campo.getSelectedItem().toString(), desde.getText(), hasta.getText());
            mostrarRegistros(tabla, resultado);
            mensaje("Rango consultado: " + resultado.size() + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void actualizarPorCondicion() {
        try {
            Condicion condicion = solicitarCondicion("Condición para actualizar registros", false);
            if (condicion == null) return;
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            JComboBox<String> campoCambio = new JComboBox<>(nombresCampos(tabla));
            JTextField nuevoValor = new JTextField();
            JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
            panel.add(new JLabel("Campo que se modificará:")); panel.add(campoCambio);
            panel.add(new JLabel("Nuevo valor:")); panel.add(nuevoValor);
            if (JOptionPane.showConfirmDialog(this, panel, "Datos de actualización", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
            String destino = campoCambio.getSelectedItem().toString();
            if (destino.equalsIgnoreCase("id")) throw new IllegalArgumentException("No se permite modificar la clave primaria mediante una actualización por condición.");
            java.util.List<Registro> afectados = gestor.buscarPorCondicion(tabla.getNombre(), condicion.campo, condicion.operador,
                    condicion.valor1, condicion.operador.equals("BETWEEN") ? condicion.valor2 : null);
            if (JOptionPane.showConfirmDialog(this, "Se actualizarán " + afectados.size() + " registro(s). ¿Continuar?",
                    "Confirmar actualización masiva", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Map<String, String> cambio = new LinkedHashMap<>(); cambio.put(destino, nuevoValor.getText());
            int cantidad = gestor.actualizarPorCondicion(tabla.getNombre(), condicion.campo, condicion.operador,
                    condicion.valor1, condicion.operador.equals("BETWEEN") ? condicion.valor2 : null, cambio);
            cargarRegistros(); mensaje("Actualización completada: " + cantidad + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void eliminarPorCondicion() {
        try {
            Condicion c = solicitarCondicion("Condición para eliminar registros", false);
            if (c == null) return;
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            java.util.List<Registro> afectados = gestor.buscarPorCondicion(tabla.getNombre(), c.campo, c.operador, c.valor1,
                    c.operador.equals("BETWEEN") ? c.valor2 : null);
            if (JOptionPane.showConfirmDialog(this, "Se eliminarán " + afectados.size() + " registro(s). ¿Continuar?",
                    "Confirmar eliminación masiva", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
            int cantidad = gestor.eliminarPorCondicion(tabla.getNombre(), c.campo, c.operador, c.valor1,
                    c.operador.equals("BETWEEN") ? c.valor2 : null);
            cargarRegistros(); mensaje("Eliminación completada: " + cantidad + " registro(s).");
        } catch (Exception ex) { mostrarError(ex); }
    }


    private void verEsquema() {
        try {
            Tabla tabla = gestor.obtenerTabla(nombreTabla());
            StringBuilder texto = new StringBuilder("Tabla: ").append(tabla.getNombre()).append("\n\n");
            texto.append(String.format("%-20s %-12s %s\n", "COLUMNA", "TIPO", "REGLA"));
            texto.append("-----------------------------------------------\n");
            for (Campo campo : tabla.getCampos()) {
                texto.append(String.format("%-20s %-12s %s\n", campo.getNombre(), campo.getTipo(),
                        campo.getNombre().equals("id") ? "Clave primaria (índice AVL)" : ""));
            }
            JTextArea area = new JTextArea(texto.toString(), 14, 48);
            area.setEditable(false);
            area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            JOptionPane.showMessageDialog(this, new JScrollPane(area), "Estructura de la tabla", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) { mostrarError(ex); }
    }

    private void importarScript() {
        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle("Seleccionar script SQL");
        selector.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Scripts SQL (*.sql)", "sql"));
        if (selector.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path archivo = selector.getSelectedFile().toPath();
        if (JOptionPane.showConfirmDialog(this,
                "Se ejecutarán las sentencias del archivo:\n" + archivo.getFileName() +
                "\nLas operaciones confirmadas se guardarán en el CSV. ¿Continuar?",
                "Confirmar importación", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            java.util.List<String> resultados = new EjecutorScript(gestor).ejecutarArchivo(archivo);
            actualizarSelector();
            cargarRegistros();
            for (String resultado : resultados) mensaje(resultado);
            mensaje("Script importado correctamente: " + resultados.size() + " sentencia(s).");
        } catch (Exception ex) {
            actualizarSelector();
            cargarRegistros();
            mostrarError(ex);
            mensaje("Si el script falló a mitad de ejecución, las sentencias anteriores ya confirmadas permanecen guardadas.");
        }
    }

    private void visualizarAVL() {
        try { new PanelArbolAVL(this, gestor, nombreTabla()).setVisible(true); }
        catch (Exception ex) { mostrarError(ex); }
    }

    private static class Condicion {
        final String campo, operador, valor1, valor2;
        Condicion(String campo, String operador, String valor1, String valor2) {
            this.campo = campo; this.operador = operador; this.valor1 = valor1; this.valor2 = valor2;
        }
    }
}
