package minidb.motor;

import minidb.modelo.Registro;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Fachada de operaciones CRUD y consultas sobre el gestor. */
public class MotorCRUD {
    private final GestorBD gestor;
    public MotorCRUD(GestorBD gestor) { this.gestor = gestor; }
    public void insertar(String tabla, Map<String,String> datos) throws IOException { gestor.insertar(tabla, datos); }
    public void actualizar(String tabla, int id, Map<String,String> datos) throws IOException { gestor.actualizar(tabla, id, datos); }
    public void eliminar(String tabla, int id) throws IOException { gestor.eliminar(tabla, id); }
    public Registro buscar(String tabla, int id) { return gestor.buscar(tabla, id); }
    public List<Registro> seleccionarTodos(String tabla) { return gestor.listar(tabla); }
    public List<Registro> seleccionarRango(String tabla, int desde, int hasta) { return gestor.rango(tabla, desde, hasta); }
}