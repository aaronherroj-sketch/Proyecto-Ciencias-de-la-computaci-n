package minidb.modelo;

import minidb.arbol.ArbolAVL;
import java.io.Serializable;
import java.util.*;

public class Tabla implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String nombre;
    private final List<Campo> campos;
    /** Único almacenamiento de los registros: un AVL cuya clave es la clave primaria id y cuyo valor es el Registro. */
    private final ArbolAVL<Registro> indice = new ArbolAVL<>();

    public Tabla(String nombre, List<Campo> campos) {
        if (nombre == null || !nombre.matches("[A-Za-z_][A-Za-z0-9_]*"))
            throw new IllegalArgumentException("Nombre de tabla inválido: " + nombre);
        if (campos == null) throw new IllegalArgumentException("El esquema de la tabla es obligatorio.");
        this.nombre = nombre.toLowerCase(Locale.ROOT);
        this.campos = new ArrayList<>(campos);
        validarEsquema();
    }
    private void validarEsquema() {
        if (campos.isEmpty() || !campos.get(0).getNombre().equals("id") ||
                campos.get(0).getTipo() != TipoDato.INT)
            throw new IllegalArgumentException("La primera columna debe ser id:INT y será la clave primaria.");
        Set<String> nombres = new HashSet<>();
        for (Campo c : campos) {
            if (c == null) throw new IllegalArgumentException("El esquema contiene un campo nulo.");
            if (!nombres.add(c.getNombre())) throw new IllegalArgumentException("Campo duplicado: " + c.getNombre());
        }
    }
    public String getNombre() { return nombre; }
    public List<Campo> getCampos() { return Collections.unmodifiableList(campos); }
    public ArbolAVL<Registro> getIndice() { return indice; }
    /** Número de registros (O(1)). */
    public int cantidad() { return indice.tamano(); }
    /** Elimina todos los registros. */
    public void vaciar() { indice.vaciar(); }

    /** Búsqueda por clave primaria, O(log n). */
    public Registro obtener(int id) { return indice.obtener(id); }

    /** Inserta en el AVL; el propio árbol detecta la clave duplicada, O(log n). */
    public void insertar(Registro r) {
        int id = (Integer) r.obtener("id");
        if (!indice.insertar(id, r)) throw new IllegalArgumentException("La clave primaria " + id + " ya existe.");
    }

    /** Reemplaza el registro idAnterior por uno nuevo (que puede cambiar de id). */
    public void reemplazar(int idAnterior, Registro nuevo) {
        if (!indice.buscar(idAnterior)) throw new IllegalArgumentException("No existe el ID " + idAnterior);
        int nuevoId = (Integer) nuevo.obtener("id");
        if (nuevoId == idAnterior) { indice.actualizar(idAnterior, nuevo); return; }   // misma clave: el árbol no cambia de forma
        if (indice.buscar(nuevoId)) throw new IllegalArgumentException("La nueva clave primaria ya existe.");
        indice.eliminar(idAnterior);
        indice.insertar(nuevoId, nuevo);
    }

    /** Elimina del AVL (con rebalanceo) y devuelve el registro eliminado, O(log n). */
    public Registro eliminar(int id) {
        Registro r = indice.obtener(id);
        if (r == null) throw new IllegalArgumentException("No existe el ID " + id);
        indice.eliminar(id);
        return r;
    }

    /** Todos los registros en orden ascendente de id (recorrido inorden), O(n). */
    public List<Registro> listar() { return indice.valoresInOrden(); }

    /** Registros con id en [desde, hasta], O(log n + k). */
    public List<Registro> rango(int desde, int hasta) { return indice.valoresRango(desde, hasta); }
}
