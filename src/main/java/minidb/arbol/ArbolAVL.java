package minidb.arbol;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Árbol AVL propio que mapea claves enteras a valores (en MiniDB, id -> Registro).
 * Es el almacenamiento real de cada tabla: no hay otra estructura que guarde los registros.
 *
 * Invariantes: (1) orden de BST: izquierdo &lt; clave &lt; derecho; (2) altura(n) = 1 + max(altura hijos);
 * (3) |altura(izq) - altura(der)| &lt;= 1 en todos los nodos. {@link #esValido()} los comprueba.
 *
 * Complejidad: insertar, buscar, obtener, actualizar y eliminar O(log n); inorden O(n);
 * rango O(log n + k); espacio O(n).
 */
public class ArbolAVL<V> implements Serializable {
    private static final long serialVersionUID = 2L;
    private NodoAVL<V> raiz;
    private int tamano;
    private boolean cambio;   // indica si la última inserción/eliminación modificó el árbol

    // ------------------------------------------------------------------ utilidades de altura y rotación

    private int altura(NodoAVL<V> n) { return n == null ? 0 : n.altura; }
    private int factor(NodoAVL<V> n) { return n == null ? 0 : altura(n.izquierdo) - altura(n.derecho); }
    private void actualizar(NodoAVL<V> n) { n.altura = 1 + Math.max(altura(n.izquierdo), altura(n.derecho)); }

    private NodoAVL<V> rotarDerecha(NodoAVL<V> y) {
        NodoAVL<V> x = y.izquierdo, t = x.derecho;
        x.derecho = y; y.izquierdo = t;
        actualizar(y); actualizar(x); return x;
    }
    private NodoAVL<V> rotarIzquierda(NodoAVL<V> x) {
        NodoAVL<V> y = x.derecho, t = y.izquierdo;
        y.izquierdo = x; x.derecho = t;
        actualizar(x); actualizar(y); return y;
    }

    /** Recalcula la altura de n y aplica la rotación (simple o doble) que restablezca |FE| &lt;= 1. */
    private NodoAVL<V> balancear(NodoAVL<V> n) {
        actualizar(n);
        int f = factor(n);
        if (f > 1) {
            if (factor(n.izquierdo) < 0) n.izquierdo = rotarIzquierda(n.izquierdo);   // caso LR
            return rotarDerecha(n);                                                    // caso LL
        }
        if (f < -1) {
            if (factor(n.derecho) > 0) n.derecho = rotarDerecha(n.derecho);            // caso RL
            return rotarIzquierda(n);                                                  // caso RR
        }
        return n;
    }

    // ------------------------------------------------------------------ inserción

    /** Inserta la pareja clave-valor. @return false (sin modificar nada) si la clave ya existe. */
    public boolean insertar(int clave, V valor) {
        cambio = false;
        raiz = insertar(raiz, clave, valor);
        if (cambio) tamano++;
        return cambio;
    }
    /** Inserta solo la clave (valor nulo). Útil para pruebas del árbol aislado. */
    public boolean insertar(int clave) { return insertar(clave, null); }

    private NodoAVL<V> insertar(NodoAVL<V> n, int clave, V valor) {
        if (n == null) { cambio = true; return new NodoAVL<>(clave, valor); }
        if (clave < n.clave) n.izquierdo = insertar(n.izquierdo, clave, valor);
        else if (clave > n.clave) n.derecho = insertar(n.derecho, clave, valor);
        else return n;                       // clave repetida: no se modifica
        return balancear(n);
    }

    // ------------------------------------------------------------------ búsqueda

    public boolean buscar(int clave) { return nodo(clave) != null; }

    /** @return el valor asociado a la clave, o null si no existe. */
    public V obtener(int clave) {
        NodoAVL<V> n = nodo(clave);
        return n == null ? null : n.valor;
    }

    private NodoAVL<V> nodo(int clave) {
        NodoAVL<V> actual = raiz;
        while (actual != null) {
            if (clave == actual.clave) return actual;
            actual = clave < actual.clave ? actual.izquierdo : actual.derecho;
        }
        return null;
    }

    /** Reemplaza el valor de una clave existente sin alterar la forma del árbol. @return false si no existe. */
    public boolean actualizar(int clave, V valor) {
        NodoAVL<V> n = nodo(clave);
        if (n == null) return false;
        n.valor = valor;
        return true;
    }

    // ------------------------------------------------------------------ eliminación

    /** @return true si la clave existía y fue eliminada. */
    public boolean eliminar(int clave) {
        cambio = false;
        raiz = eliminar(raiz, clave);
        if (cambio) tamano--;
        return cambio;
    }

    private NodoAVL<V> eliminar(NodoAVL<V> n, int clave) {
        if (n == null) return null;
        if (clave < n.clave) n.izquierdo = eliminar(n.izquierdo, clave);
        else if (clave > n.clave) n.derecho = eliminar(n.derecho, clave);
        else {
            cambio = true;
            if (n.izquierdo == null || n.derecho == null)
                n = n.izquierdo != null ? n.izquierdo : n.derecho;
            else {                           // dos hijos: se reemplaza por el sucesor inorden
                NodoAVL<V> sucesor = minimo(n.derecho);
                n.clave = sucesor.clave;
                n.valor = sucesor.valor;
                boolean marca = cambio;
                n.derecho = eliminar(n.derecho, sucesor.clave);
                cambio = marca;
            }
        }
        if (n == null) return null;
        return balancear(n);
    }

    private NodoAVL<V> minimo(NodoAVL<V> n) {
        while (n.izquierdo != null) n = n.izquierdo;
        return n;
    }

    // ------------------------------------------------------------------ recorridos

    public List<Integer> inOrden() {
        List<Integer> claves = new ArrayList<>(); inOrden(raiz, claves, null); return claves;
    }
    /** Valores en orden ascendente de clave (inorden). */
    public List<V> valoresInOrden() {
        List<V> valores = new ArrayList<>(); inOrden(raiz, null, valores); return valores;
    }
    private void inOrden(NodoAVL<V> n, List<Integer> claves, List<V> valores) {
        if (n == null) return;
        inOrden(n.izquierdo, claves, valores);
        if (claves != null) claves.add(n.clave);
        if (valores != null) valores.add(n.valor);
        inOrden(n.derecho, claves, valores);
    }

    public List<Integer> rango(int desde, int hasta) {
        List<Integer> claves = new ArrayList<>(); rango(raiz, desde, hasta, claves, null); return claves;
    }
    /** Valores con clave en [desde, hasta], en orden ascendente. O(log n + k) por poda de subárboles. */
    public List<V> valoresRango(int desde, int hasta) {
        List<V> valores = new ArrayList<>(); rango(raiz, desde, hasta, null, valores); return valores;
    }
    private void rango(NodoAVL<V> n, int desde, int hasta, List<Integer> claves, List<V> valores) {
        if (n == null) return;
        if (n.clave > desde) rango(n.izquierdo, desde, hasta, claves, valores);
        if (n.clave >= desde && n.clave <= hasta) {
            if (claves != null) claves.add(n.clave);
            if (valores != null) valores.add(n.valor);
        }
        if (n.clave < hasta) rango(n.derecho, desde, hasta, claves, valores);
    }

    public int tamano() { return tamano; }
    public boolean estaVacio() { return raiz == null; }
    public int altura() { return altura(raiz); }
    public void vaciar() { raiz = null; tamano = 0; }

    // ------------------------------------------------------------------ verificación de invariantes

    /**
     * Comprueba los tres invariantes en todo el árbol: orden de BST (con cotas), altura almacenada
     * correcta y factor de equilibrio en {-1, 0, 1}; además, que el contador de tamaño sea exacto. O(n).
     */
    public boolean esValido() {
        int[] contador = {0};
        return verificar(raiz, Long.MIN_VALUE, Long.MAX_VALUE, contador) >= 0 && contador[0] == tamano;
    }

    /** @return la altura real del subárbol, o -1 si algún invariante se viola. */
    private int verificar(NodoAVL<V> n, long minimo, long maximo, int[] contador) {
        if (n == null) return 0;
        if (n.clave <= minimo || n.clave >= maximo) return -1;                    // invariante 1
        int hi = verificar(n.izquierdo, minimo, n.clave, contador);
        if (hi < 0) return -1;
        int hd = verificar(n.derecho, n.clave, maximo, contador);
        if (hd < 0) return -1;
        if (Math.abs(hi - hd) > 1) return -1;                                      // invariante 3
        int real = 1 + Math.max(hi, hd);
        if (n.altura != real) return -1;                                           // invariante 2
        contador[0]++;
        return real;
    }

    // ------------------------------------------------------------------ representación

    public String representar() {
        if (raiz == null) return "(árbol vacío)";
        StringBuilder sb = new StringBuilder(); representar(raiz, "", true, sb); return sb.toString();
    }
    private void representar(NodoAVL<V> n, String prefijo, boolean ultimo, StringBuilder sb) {
        if (n == null) return;
        sb.append(prefijo).append(ultimo ? "└── " : "├── ")
          .append(n.clave).append(" [h=").append(n.altura)
          .append(", FE=").append(factor(n)).append("]\n");
        List<NodoAVL<V>> hijos = new ArrayList<>();
        if (n.izquierdo != null) hijos.add(n.izquierdo);
        if (n.derecho != null) hijos.add(n.derecho);
        for (int i = 0; i < hijos.size(); i++)
            representar(hijos.get(i), prefijo + (ultimo ? "    " : "│   "), i == hijos.size() - 1, sb);
    }
}
