package minidb.motor;

import minidb.modelo.*;
import minidb.persistencia.Persistencia;
import minidb.utilidades.Validador;
import java.io.IOException;
import java.util.*;

/** Motor de reglas de negocio. El índice AVL se utiliza para la clave primaria id. */
public class GestorBD {
    private LinkedHashMap<String, Tabla> tablas = new LinkedHashMap<>();
    private final Persistencia persistencia;

    public GestorBD() { this(new Persistencia()); }
    public GestorBD(Persistencia persistencia) { this.persistencia = persistencia; }

    /** Carga en una estructura temporal; si el CSV falla, conserva el estado actual y propaga el error. */
    public void cargar() throws IOException {
        LinkedHashMap<String, Tabla> recuperadas = persistencia.cargar();
        tablas = recuperadas;
    }

    private void guardar() throws IOException { persistencia.guardar(tablas); }
    public List<String> listarTablas() { return new ArrayList<>(tablas.keySet()); }

    public Tabla obtenerTabla(String nombre) {
        if (nombre == null) throw new IllegalArgumentException("Selecciona una tabla.");
        Tabla t = tablas.get(nombre.trim().toLowerCase(Locale.ROOT));
        if (t == null) throw new IllegalArgumentException("No existe la tabla '" + nombre + "'.");
        return t;
    }

    public void crearTabla(String nombre, String esquema) throws IOException {
        crearTabla(nombre, Validador.analizarEsquema(esquema));
    }

    public void crearTabla(String nombre, List<Campo> campos) throws IOException {
        if (nombre == null) throw new IllegalArgumentException("El nombre de la tabla es obligatorio.");
        String clave = nombre.trim().toLowerCase(Locale.ROOT);
        if (!clave.matches("[a-zA-Z_][a-zA-Z0-9_]*")) throw new IllegalArgumentException("Nombre de tabla inválido.");
        if (tablas.containsKey(clave)) throw new IllegalArgumentException("La tabla ya existe.");
        Tabla t = new Tabla(clave, campos);
        tablas.put(clave, t);
        try { guardar(); } catch (IOException ex) { tablas.remove(clave); throw ex; }
    }

    public void borrarTabla(String nombre) throws IOException {
        String clave = nombre.trim().toLowerCase(Locale.ROOT);
        Tabla quitada = tablas.remove(clave);
        if (quitada == null) throw new IllegalArgumentException("No existe la tabla '" + nombre + "'.");
        try { guardar(); } catch (IOException ex) { tablas.put(clave, quitada); throw ex; }
    }

    public void insertar(String tabla, Map<String,String> valores) throws IOException {
        Tabla t = obtenerTabla(tabla);
        Registro r = construirRegistro(t, valores, null);
        t.insertar(r);
        try { guardar(); } catch (IOException ex) { t.eliminar((Integer) r.obtener("id")); throw ex; }
    }

    public void actualizar(String tabla, int id, Map<String,String> valores) throws IOException {
        Tabla t = obtenerTabla(tabla);
        Registro anterior = t.obtener(id);
        if (anterior == null) throw new IllegalArgumentException("No existe el registro con ID " + id);
        Registro nuevo = construirRegistro(t, valores, anterior);
        t.reemplazar(id, nuevo);
        try { guardar(); } catch (IOException ex) { t.reemplazar((Integer) nuevo.obtener("id"), anterior); throw ex; }
    }

    private Registro construirRegistro(Tabla t, Map<String,String> valores, Registro anterior) {
        if (valores == null) throw new IllegalArgumentException("No se recibieron valores.");
        Map<String,String> normalizados = new HashMap<>();
        for (Map.Entry<String,String> e : valores.entrySet()) {
            String nombre = e.getKey() == null ? "" : e.getKey().trim().toLowerCase(Locale.ROOT);
            if (buscarDefinicion(t, nombre) == null) throw new IllegalArgumentException("Campo inexistente: " + e.getKey());
            normalizados.put(nombre, e.getValue());
        }
        Registro r = new Registro();
        for (Campo c : t.getCampos()) {
            String texto = normalizados.get(c.getNombre());
            Object valor;
            if (texto == null && anterior != null) valor = anterior.obtener(c.getNombre());
            else if (texto == null) throw new IllegalArgumentException("Falta el valor de " + c.getNombre());
            else if (texto.trim().isEmpty() && c.getTipo() != TipoDato.TEXT)
                throw new IllegalArgumentException("El campo " + c.getNombre() + " no puede estar vacío.");
            else valor = c.getTipo().convertir(texto);
            r.poner(c.getNombre(), valor);
        }
        return r;
    }

    public void eliminar(String tabla, int id) throws IOException {
        Tabla t = obtenerTabla(tabla);
        Registro borrado = t.eliminar(id);
        try { guardar(); } catch (IOException ex) { t.insertar(borrado); throw ex; }
    }

    public Registro buscar(String tabla, int id) {
        Tabla t = obtenerTabla(tabla);
        return t.obtener(id);   // búsqueda en el AVL
    }

    public List<Registro> listar(String tabla) { return obtenerTabla(tabla).listar(); }

    public List<Registro> rango(String tabla, int desde, int hasta) {
        return rangoPorCampo(tabla, "id", String.valueOf(desde), String.valueOf(hasta));
    }

    /** Rango inclusivo para campos INT, REAL y TEXT; id utiliza el AVL. */
    public List<Registro> rangoPorCampo(String tabla, String campo, String desde, String hasta) {
        Tabla t = obtenerTabla(tabla);
        Campo c = exigirCampo(t, campo);
        if (c.getTipo() == TipoDato.BOOLEAN) throw new IllegalArgumentException("No se admiten rangos para campos BOOLEAN.");
        Object minimo = c.getTipo().convertir(desde);
        Object maximo = c.getTipo().convertir(hasta);
        if (comparar(minimo, maximo) > 0) throw new IllegalArgumentException("El límite inicial no puede superar al final.");
        if (c.getNombre().equals("id")) return t.rango((Integer) minimo, (Integer) maximo);
        List<Registro> salida = new ArrayList<>();
        for (Registro r : t.listar()) {
            Object valor = r.obtener(c.getNombre());
            if (comparar(valor, minimo) >= 0 && comparar(valor, maximo) <= 0) salida.add(r);
        }
        return salida;
    }

    public List<Registro> buscarPorCampo(String tabla, String campo, String valor) {
        return buscarPorCondicion(tabla, campo, "=", valor, null);
    }

    /** Consulta por =, !=, >, >=, <, <= y BETWEEN. */
    public List<Registro> buscarPorCondicion(String tabla, String campo, String operador, String valor, String segundoValor) {
        Tabla t = obtenerTabla(tabla);
        Campo c = exigirCampo(t, campo);
        if (operador == null) throw new IllegalArgumentException("Debes seleccionar un operador de consulta.");
        String op = operador.trim().toUpperCase(Locale.ROOT);
        if (!Arrays.asList("=", "!=", ">", ">=", "<", "<=", "BETWEEN").contains(op))
            throw new IllegalArgumentException("Operador no soportado: " + operador);
        if ((op.equals("BETWEEN") || !op.equals("=") && !op.equals("!=")) && c.getTipo() == TipoDato.BOOLEAN)
            throw new IllegalArgumentException("Los operadores de rango no se admiten para BOOLEAN.");
        Object primero = c.getTipo().convertir(valor);
        Object segundo = op.equals("BETWEEN") ? c.getTipo().convertir(segundoValor) : null;
        if (op.equals("BETWEEN") && comparar(primero, segundo) > 0)
            throw new IllegalArgumentException("El límite inicial no puede superar al final.");
        if (c.getNombre().equals("id") && op.equals("=")) {
            Registro r = buscar(tabla, (Integer) primero);
            return r == null ? new ArrayList<>() : new ArrayList<>(Collections.singletonList(r));
        }
        List<Registro> salida = new ArrayList<>();
        for (Registro r : t.listar()) {
            int cmp = comparar(r.obtener(c.getNombre()), primero);
            boolean coincide;
            switch (op) {
                case "=": coincide = cmp == 0; break;
                case "!=": coincide = cmp != 0; break;
                case ">": coincide = cmp > 0; break;
                case ">=": coincide = cmp >= 0; break;
                case "<": coincide = cmp < 0; break;
                case "<=": coincide = cmp <= 0; break;
                default: coincide = cmp >= 0 && comparar(r.obtener(c.getNombre()), segundo) <= 0;
            }
            if (coincide) salida.add(r);
        }
        return salida;
    }

    public int actualizarPorCampo(String tabla, String campo, String valor, Map<String,String> cambios) throws IOException {
        return actualizarPorCondicion(tabla, campo, "=", valor, null, cambios);
    }

    /** Actualiza en lote: valida primero y persiste una sola vez. */
    public int actualizarPorCondicion(String tabla, String campo, String operador, String valor,
                                      String segundoValor, Map<String,String> cambios) throws IOException {
        Tabla t = obtenerTabla(tabla);
        if (cambios == null || cambios.isEmpty()) throw new IllegalArgumentException("Indica al menos un campo para actualizar.");
        for (String nombre : cambios.keySet()) {
            Campo c = exigirCampo(t, nombre);
            if (c.getNombre().equals("id")) throw new IllegalArgumentException("La clave primaria id no se modifica mediante actualización por condición.");
        }
        List<Registro> encontrados = buscarPorCondicion(tabla, campo, operador, valor, segundoValor);
        List<Registro> estadoAnterior = t.listar();
        List<Registro> nuevos = new ArrayList<>();
        for (Registro anterior : encontrados) nuevos.add(construirRegistro(t, cambios, anterior));
        if (encontrados.isEmpty()) return 0;
        for (int i = 0; i < encontrados.size(); i++) t.reemplazar((Integer) encontrados.get(i).obtener("id"), nuevos.get(i));
        try { guardar(); }
        catch (IOException ex) {
            t.vaciar();
            for (Registro anterior : estadoAnterior) t.insertar(anterior);
            throw ex;
        }
        return encontrados.size();
    }

    public int eliminarPorCampo(String tabla, String campo, String valor) throws IOException {
        return eliminarPorCondicion(tabla, campo, "=", valor, null);
    }

    /** Elimina en lote y restaura todos los registros si no se puede persistir. */
    public int eliminarPorCondicion(String tabla, String campo, String operador, String valor, String segundoValor) throws IOException {
        Tabla t = obtenerTabla(tabla);
        List<Registro> encontrados = buscarPorCondicion(tabla, campo, operador, valor, segundoValor);
        if (encontrados.isEmpty()) return 0;
        for (Registro r : encontrados) t.eliminar((Integer) r.obtener("id"));
        try { guardar(); }
        catch (IOException ex) { for (Registro r : encontrados) t.insertar(r); throw ex; }
        return encontrados.size();
    }

    private Campo exigirCampo(Tabla t, String nombre) {
        Campo c = buscarDefinicion(t, nombre == null ? "" : nombre.trim().toLowerCase(Locale.ROOT));
        if (c == null) throw new IllegalArgumentException("Campo inexistente: " + nombre);
        return c;
    }

    private Campo buscarDefinicion(Tabla t, String nombre) {
        for (Campo c : t.getCampos()) if (c.getNombre().equalsIgnoreCase(nombre)) return c;
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private int comparar(Object a, Object b) {
        if (a == null || b == null) throw new IllegalArgumentException("No se pueden comparar valores nulos.");
        if (!a.getClass().equals(b.getClass())) throw new IllegalArgumentException("Los valores comparados tienen tipos incompatibles.");
        return ((Comparable) a).compareTo(b);
    }

    public String verAVL(String tabla) { return obtenerTabla(tabla).getIndice().representar(); }
}
