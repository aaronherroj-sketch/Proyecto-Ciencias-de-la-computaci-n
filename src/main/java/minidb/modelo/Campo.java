package minidb.modelo;

import java.io.Serializable;

public class Campo implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String nombre;
    private final TipoDato tipo;

    public Campo(String nombre, TipoDato tipo) {
        if (nombre == null || !nombre.matches("[A-Za-z_][A-Za-z0-9_]*"))
            throw new IllegalArgumentException("Nombre de campo inválido: " + nombre);
        if (tipo == null) throw new IllegalArgumentException("El tipo de dato del campo es obligatorio.");
        this.nombre = nombre.toLowerCase(java.util.Locale.ROOT);
        this.tipo = tipo;
    }
    public String getNombre() { return nombre; }
    public TipoDato getTipo() { return tipo; }
}