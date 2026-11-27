package minidb.arbol;

import java.io.Serializable;

/** Nodo del árbol AVL: clave entera, valor asociado (el registro), altura e hijos. */
public class NodoAVL<V> implements Serializable {
    private static final long serialVersionUID = 2L;
    int clave;
    V valor;
    int altura = 1;
    NodoAVL<V> izquierdo;
    NodoAVL<V> derecho;

    NodoAVL(int clave, V valor) { this.clave = clave; this.valor = valor; }
    public int getClave() { return clave; }
    public V getValor() { return valor; }
    public int getAltura() { return altura; }
}
