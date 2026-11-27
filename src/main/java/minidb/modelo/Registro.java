package minidb.modelo;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

public class Registro implements Serializable {
    private static final long serialVersionUID = 1L;
    private final LinkedHashMap<String, Object> valores = new LinkedHashMap<>();

    public void poner(String campo, Object valor) { valores.put(campo.toLowerCase(), valor); }
    public Object obtener(String campo) { return valores.get(campo.toLowerCase()); }
    public Map<String, Object> getValores() { return new LinkedHashMap<>(valores); }
}