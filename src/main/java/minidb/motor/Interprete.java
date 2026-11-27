package minidb.motor;

import minidb.modelo.Campo;
import minidb.modelo.Registro;
import minidb.modelo.Tabla;

import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Intérprete de comandos SQL-like. Es el único parser del proyecto: lo usan el REPL
 * ({@code interfaz.Repl}) y el importador de scripts ({@link EjecutorScript}).
 *
 * Comandos: CREATE TABLE, DROP TABLE, SHOW TABLES, DESCRIBE, INSERT INTO ... VALUES,
 * SELECT * FROM [WHERE], UPDATE ... SET ... WHERE, DELETE FROM ... WHERE, TREE.
 * Condición WHERE (una sola): campo {=, !=, <>, &gt;, &gt;=, &lt;, &lt;=} valor | campo BETWEEN a AND b.
 */
public class Interprete {
    private static final Pattern CONDICION = Pattern.compile(
            "(?is)^(\\w+)\\s*(?:(>=|<=|!=|<>|=|>|<)\\s*(.+)|BETWEEN\\s+(.+?)\\s+AND\\s+(.+))$");

    private final GestorBD gestor;

    public Interprete(GestorBD gestor) { this.gestor = gestor; }

    /**
     * Ejecuta una sentencia.
     * @param mostrarFilas true: SELECT devuelve la tabla de resultados (REPL);
     *                     false: SELECT devuelve solo un resumen (importación de scripts).
     */
    public String ejecutar(String sql, boolean mostrarFilas) throws IOException {
        String s = sql == null ? "" : sql.trim();
        while (s.endsWith(";")) s = s.substring(0, s.length() - 1).trim();
        if (s.isEmpty() || s.startsWith("--")) return "";

        Matcher m = Pattern.compile("(?is)^CREATE\\s+TABLE\\s+(\\w+)\\s*\\((.*)\\)$").matcher(s);
        if (m.matches()) {
            gestor.crearTabla(m.group(1), normalizarEsquema(m.group(2)));
            return "Tabla creada: " + m.group(1);
        }

        m = Pattern.compile("(?is)^INSERT\\s+INTO\\s+(\\w+)\\s+VALUES\\s*\\((.*)\\)$").matcher(s);
        if (m.matches()) {
            Tabla t = gestor.obtenerTabla(m.group(1));
            List<String> valores = separarPorComas(m.group(2));
            if (valores.size() != t.getCampos().size())
                throw new IllegalArgumentException("Cantidad de valores (" + valores.size()
                        + ") distinta al esquema (" + t.getCampos().size() + ").");
            Map<String, String> datos = new LinkedHashMap<>();
            for (int i = 0; i < valores.size(); i++) datos.put(t.getCampos().get(i).getNombre(), valores.get(i));
            gestor.insertar(t.getNombre(), datos);
            return "Registro insertado en " + t.getNombre();
        }

        m = Pattern.compile("(?is)^SELECT\\s+\\*\\s+FROM\\s+(\\w+)(?:\\s+WHERE\\s+(.+))?$").matcher(s);
        if (m.matches()) {
            List<Registro> filas = m.group(2) == null ? gestor.listar(m.group(1))
                    : consultar(m.group(1), m.group(2));
            if (!mostrarFilas)
                return "Consulta ejecutada: " + filas.size() + " registro(s) en " + m.group(1);
            return formatearTabla(gestor.obtenerTabla(m.group(1)), filas);
        }

        m = Pattern.compile("(?is)^UPDATE\\s+(\\w+)\\s+SET\\s+(.+?)\\s+WHERE\\s+(.+)$").matcher(s);
        if (m.matches()) {
            Map<String, String> cambios = new LinkedHashMap<>();
            for (String asignacion : separarPorComas(m.group(2))) {
                int igual = indiceIgualFueraDeComillas(asignacion);
                if (igual <= 0) throw new IllegalArgumentException("Asignación inválida en SET: " + asignacion);
                cambios.put(asignacion.substring(0, igual).trim(), asignacion.substring(igual + 1).trim());
            }
            String[] c = analizarCondicion(m.group(3));
            int n = gestor.actualizarPorCondicion(m.group(1), c[0], c[1], c[2], c[3], cambios);
            return "Registros actualizados: " + n;
        }

        m = Pattern.compile("(?is)^DELETE\\s+FROM\\s+(\\w+)\\s+WHERE\\s+(.+)$").matcher(s);
        if (m.matches()) {
            String[] c = analizarCondicion(m.group(2));
            return "Registros eliminados: " + gestor.eliminarPorCondicion(m.group(1), c[0], c[1], c[2], c[3]);
        }

        m = Pattern.compile("(?is)^DROP\\s+TABLE\\s+(\\w+)$").matcher(s);
        if (m.matches()) { gestor.borrarTabla(m.group(1)); return "Tabla eliminada: " + m.group(1); }

        m = Pattern.compile("(?is)^(?:DESCRIBE|DESC)\\s+(\\w+)$").matcher(s);
        if (m.matches()) return describir(gestor.obtenerTabla(m.group(1)));

        m = Pattern.compile("(?is)^TREE\\s+(\\w+)$").matcher(s);
        if (m.matches()) return "Árbol AVL de " + m.group(1) + ":\n" + gestor.verAVL(m.group(1));

        if (s.matches("(?is)^SHOW\\s+TABLES$")) return "Tablas: " + gestor.listarTablas();
        if (s.matches("(?is)^EXIT$|^QUIT$")) return "Fin del script.";

        String pista = "";
        if (s.matches("(?is)^(UPDATE|DELETE)\\b.*")) pista = " (UPDATE y DELETE requieren cláusula WHERE)";
        throw new IllegalArgumentException("Sentencia no reconocida: " + s + pista + ". Escribe HELP para ver los comandos.");
    }

    // ------------------------------------------------------------------ consultas

    private List<Registro> consultar(String tabla, String condicion) {
        String[] c = analizarCondicion(condicion);
        return gestor.buscarPorCondicion(tabla, c[0], c[1], c[2], c[3]);
    }

    /** @return {campo, operador, valor, segundoValor(solo BETWEEN)} */
    private String[] analizarCondicion(String texto) {
        Matcher m = CONDICION.matcher(texto.trim());
        if (!m.matches())
            throw new IllegalArgumentException("Condición WHERE inválida: " + texto
                    + ". Usa: campo (=, !=, >, >=, <, <=) valor  |  campo BETWEEN a AND b");
        if (m.group(2) != null) {
            String op = m.group(2).equals("<>") ? "!=" : m.group(2);
            return new String[]{m.group(1), op, m.group(3).trim(), null};
        }
        return new String[]{m.group(1), "BETWEEN", m.group(4).trim(), m.group(5).trim()};
    }

    // ------------------------------------------------------------------ formato

    private String describir(Tabla t) {
        StringBuilder sb = new StringBuilder("Tabla " + t.getNombre() + ":\n");
        for (Campo c : t.getCampos())
            sb.append("  ").append(c.getNombre()).append(" ").append(c.getTipo())
              .append(c.getNombre().equals("id") ? "  (clave primaria, indexada con AVL)" : "").append("\n");
        sb.append("Registros: ").append(t.cantidad());
        return sb.toString();
    }

    private String formatearTabla(Tabla t, List<Registro> filas) {
        List<Campo> campos = t.getCampos();
        int[] ancho = new int[campos.size()];
        for (int i = 0; i < ancho.length; i++) ancho[i] = campos.get(i).getNombre().length();
        List<String[]> celdas = new ArrayList<>();
        for (Registro r : filas) {
            String[] fila = new String[ancho.length];
            for (int i = 0; i < ancho.length; i++) {
                fila[i] = String.valueOf(r.obtener(campos.get(i).getNombre()));
                ancho[i] = Math.max(ancho[i], fila[i].length());
            }
            celdas.add(fila);
        }
        StringBuilder sb = new StringBuilder();
        String[] cab = new String[ancho.length];
        for (int i = 0; i < cab.length; i++) cab[i] = campos.get(i).getNombre();
        sb.append(linea(cab, ancho)).append("\n");
        StringBuilder sep = new StringBuilder();
        for (int i = 0; i < ancho.length; i++) {
            if (i > 0) sep.append("-+-");
            for (int k = 0; k < ancho[i]; k++) sep.append('-');
        }
        sb.append(sep).append("\n");
        for (String[] fila : celdas) sb.append(linea(fila, ancho)).append("\n");
        sb.append("(").append(filas.size()).append(" fila(s))");
        return sb.toString();
    }

    private String linea(String[] valores, int[] ancho) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < valores.length; i++) {
            if (i > 0) sb.append(" | ");
            sb.append(valores[i]);
            for (int k = valores[i].length(); k < ancho[i]; k++) sb.append(' ');
        }
        return sb.toString().replaceAll("\\s+$", "");
    }

    // ------------------------------------------------------------------ utilidades de texto

    /** Acepta "campo:TIPO" y también "campo TIPO". */
    private String normalizarEsquema(String esquema) {
        List<String> partes = new ArrayList<>();
        for (String p : separarPorComas(esquema)) {
            String x = p.trim();
            if (!x.contains(":")) x = x.replaceFirst("\\s+", ":");
            partes.add(x);
        }
        return String.join(", ", partes);
    }

    private int indiceIgualFueraDeComillas(String texto) {
        boolean simple = false, doble = false;
        for (int i = 0; i < texto.length(); i++) {
            char ch = texto.charAt(i);
            if (ch == '\'' && !doble) simple = !simple;
            else if (ch == '"' && !simple) doble = !doble;
            else if (ch == '=' && !simple && !doble) return i;
        }
        return -1;
    }

    /** Separa por comas ignorando las que están dentro de comillas. */
    public static List<String> separarPorComas(String texto) {
        List<String> valores = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean simple = false, doble = false;
        for (int i = 0; i < texto.length(); i++) {
            char ch = texto.charAt(i);
            if (ch == '\'' && !doble) simple = !simple;
            else if (ch == '"' && !simple) doble = !doble;
            if (ch == ',' && !simple && !doble) { valores.add(actual.toString().trim()); actual.setLength(0); }
            else actual.append(ch);
        }
        valores.add(actual.toString().trim());
        return valores;
    }

    /** Separa un texto en sentencias por ';' (fuera de comillas) y descarta líneas de comentario "--". */
    public static List<String> separarSentencias(String contenido) {
        StringBuilder limpio = new StringBuilder();
        for (String linea : contenido.split("\\r?\\n", -1))
            if (!linea.trim().startsWith("--")) limpio.append(linea).append('\n');
        List<String> salida = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean simple = false, doble = false;
        for (int i = 0; i < limpio.length(); i++) {
            char ch = limpio.charAt(i);
            if (ch == '\'' && !doble) simple = !simple;
            else if (ch == '"' && !simple) doble = !doble;
            if (ch == ';' && !simple && !doble) { agregar(salida, actual); actual.setLength(0); }
            else actual.append(ch);
        }
        agregar(salida, actual);
        return salida;
    }

    private static void agregar(List<String> salida, StringBuilder texto) {
        String s = texto.toString().trim();
        if (!s.isEmpty()) salida.add(s);
    }

    /** true si el texto tiene comillas o paréntesis sin cerrar (la sentencia continúa en la línea siguiente). */
    public static boolean estaIncompleta(String texto) {
        boolean simple = false, doble = false;
        int parentesis = 0;
        for (int i = 0; i < texto.length(); i++) {
            char ch = texto.charAt(i);
            if (ch == '\'' && !doble) simple = !simple;
            else if (ch == '"' && !simple) doble = !doble;
            else if (!simple && !doble) {
                if (ch == '(') parentesis++;
                else if (ch == ')') parentesis--;
            }
        }
        return simple || doble || parentesis > 0;
    }
}
