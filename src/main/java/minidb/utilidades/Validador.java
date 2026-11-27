package minidb.utilidades;

import minidb.modelo.*;
import java.util.*;

public final class Validador {
    private Validador() {}
    public static List<Campo> analizarEsquema(String texto) {
        List<Campo> campos = new ArrayList<>();
        for (String parte : texto.split(",")) {
            String[] par = parte.trim().split(":");
            if (par.length != 2) throw new IllegalArgumentException("Formato de campo incorrecto. Usa nombre:TIPO.");
            TipoDato tipo;
            try { tipo = TipoDato.valueOf(par[1].trim().toUpperCase()); }
            catch (Exception ex) { throw new IllegalArgumentException("Tipo inválido: " + par[1]); }
            campos.add(new Campo(par[0].trim(), tipo));
        }
        return campos;
    }
}