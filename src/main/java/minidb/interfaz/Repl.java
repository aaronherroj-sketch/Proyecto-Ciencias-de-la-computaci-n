package minidb.interfaz;

import minidb.motor.EjecutorScript;
import minidb.motor.GestorBD;
import minidb.motor.Interprete;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.List;

/**
 * REPL (Read-Eval-Print Loop): el usuario escribe comandos SQL-like, se ejecutan y se imprime el resultado.
 * El punto y coma final es opcional; una sentencia con comillas o paréntesis abiertos continúa en la línea siguiente.
 */
public class Repl {
    private static final String PROMPT = "minidb> ";
    private static final String CONTINUACION = "   ...> ";

    private final Interprete interprete;
    private final EjecutorScript ejecutorScript;
    private final BufferedReader entrada;
    private final PrintStream salida;

    public Repl(GestorBD gestor) { this(gestor, System.in, utf8(System.out)); }

    private static PrintStream utf8(PrintStream base) {
        try { return new PrintStream(base, true, "UTF-8"); }
        catch (java.io.UnsupportedEncodingException ex) { return base; }
    }

    public Repl(GestorBD gestor, InputStream in, PrintStream out) {
        this.interprete = new Interprete(gestor);
        this.ejecutorScript = new EjecutorScript(gestor);
        this.entrada = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.salida = out;
    }

    public void iniciar() {
        salida.println("MiniDB (índice AVL) - consola de comandos. Escribe HELP para ayuda, EXIT para salir.");
        boolean continuar = true;
        while (continuar) {
            String texto = leerSentencia();
            if (texto == null) break;                       // fin de la entrada (Ctrl+D / Ctrl+Z)
            texto = texto.trim();
            if (texto.isEmpty()) continue;
            continuar = procesar(texto);
        }
        salida.println("Hasta pronto.");
    }

    /** Lee una línea y, si quedó una comilla o paréntesis abierto, sigue leyendo líneas. */
    private String leerSentencia() {
        try {
            salida.print(PROMPT); salida.flush();
            String linea = entrada.readLine();
            if (linea == null) return null;
            StringBuilder acumulado = new StringBuilder(linea);
            while (Interprete.estaIncompleta(acumulado.toString())) {
                salida.print(CONTINUACION); salida.flush();
                String mas = entrada.readLine();
                if (mas == null) break;
                acumulado.append('\n').append(mas);
            }
            return acumulado.toString();
        } catch (IOException ex) {
            return null;
        }
    }

    /** @return false si el usuario pidió salir. */
    private boolean procesar(String texto) {
        List<String> sentencias = Interprete.separarSentencias(texto);
        for (String sentencia : sentencias) {
            String limpia = sentencia.trim();
            String palabra = limpia.toLowerCase();
            if (palabra.equals("exit") || palabra.equals("quit")) return false;
            if (palabra.equals("help") || palabra.equals("?")) { salida.println(ayuda()); continue; }
            if (palabra.startsWith("source ")) { ejecutarArchivo(limpia.substring(7).trim()); continue; }
            try {
                String resultado = interprete.ejecutar(limpia, true);
                if (!resultado.isEmpty()) salida.println(resultado);
            } catch (Exception ex) {
                salida.println("Error: " + ex.getMessage());
            }
        }
        return true;
    }

    private void ejecutarArchivo(String ruta) {
        String limpia = ruta;
        if (limpia.endsWith(";")) limpia = limpia.substring(0, limpia.length() - 1).trim();
        if (limpia.length() >= 2 && (limpia.startsWith("'") && limpia.endsWith("'")
                || limpia.startsWith("\"") && limpia.endsWith("\"")))
            limpia = limpia.substring(1, limpia.length() - 1);
        try {
            List<String> r = ejecutorScript.ejecutarArchivo(Paths.get(limpia));
            salida.println("Script ejecutado: " + r.size() + " sentencia(s).");
        } catch (java.nio.file.NoSuchFileException ex) {
            salida.println("Error: no se encontró el archivo '" + limpia + "'. Revisa la ruta (relativa a la carpeta desde la que ejecutaste el programa).");
        } catch (Exception ex) {
            salida.println("Error: " + ex.getMessage());
        }
    }

    private String ayuda() {
        return String.join("\n",
            "Comandos (mayúsculas/minúsculas indistintas, ';' opcional):",
            "  CREATE TABLE t (id:INT, nombre:TEXT, nota:REAL, activo:BOOLEAN)   -- la 1.ª columna debe ser id:INT",
            "  DROP TABLE t",
            "  SHOW TABLES",
            "  DESCRIBE t",
            "  INSERT INTO t VALUES (1, 'Ana', 4.5, true)",
            "  SELECT * FROM t",
            "  SELECT * FROM t WHERE campo <op> valor      -- <op>: =  !=  >  >=  <  <=",
            "  SELECT * FROM t WHERE campo BETWEEN a AND b",
            "  UPDATE t SET campo = valor [, campo2 = valor2] WHERE condición",
            "  DELETE FROM t WHERE condición",
            "  TREE t                                      -- muestra el árbol AVL de la tabla",
            "  SOURCE ruta/archivo.sql                     -- ejecuta un script (p. ej. datasets/pequeno.sql)",
            "  HELP | EXIT",
            "Notas: la búsqueda 'id = n' y los rangos sobre id usan el índice AVL; los demás campos recorren la tabla.",
            "       UPDATE y DELETE exigen WHERE. La clave primaria id no se puede modificar con UPDATE.");
    }
}
