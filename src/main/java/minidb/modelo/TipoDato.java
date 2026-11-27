package minidb.modelo;

public enum TipoDato {
    INT, TEXT, REAL, BOOLEAN;

    public Object convertir(String texto) {
        String v = texto == null ? "" : texto.trim();
        try {
            switch (this) {
                case INT: return Integer.parseInt(v);
                case REAL:
                    double numero = Double.parseDouble(v);
                    if (!Double.isFinite(numero)) throw new IllegalArgumentException("REAL debe ser un número finito.");
                    return numero;
                case BOOLEAN:
                    if (!v.equalsIgnoreCase("true") && !v.equalsIgnoreCase("false"))
                        throw new IllegalArgumentException("Para BOOLEAN escribe true o false.");
                    return Boolean.parseBoolean(v);
                case TEXT:
                default:
                    if (v.contains("\n") || v.contains("\r"))
                        throw new IllegalArgumentException("El texto no puede contener saltos de línea en el archivo CSV.");
                    if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\"")) ||
                            (v.startsWith("'") && v.endsWith("'"))))
                        return v.substring(1, v.length() - 1);
                    return v;
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("El valor '" + texto + "' no corresponde al tipo " + this + ".");
        }
    }
}