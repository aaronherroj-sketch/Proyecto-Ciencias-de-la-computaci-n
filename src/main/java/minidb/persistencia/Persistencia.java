package minidb.persistencia;

import minidb.modelo.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Persistencia CSV: TABLE guarda esquemas y RECORD almacena filas. */
public class Persistencia {
    private final Path archivo;
    public Persistencia() { this(Paths.get("data", "minidb.csv")); }
    public Persistencia(Path archivo) { this.archivo = archivo; }

    public LinkedHashMap<String, Tabla> cargar() throws IOException {
        LinkedHashMap<String, Tabla> tablas = new LinkedHashMap<>();
        if (!Files.exists(archivo)) return tablas;
        List<String> lineas = Files.readAllLines(archivo, StandardCharsets.UTF_8);
        for (int numero = 0; numero < lineas.size(); numero++) {
            String linea = lineas.get(numero);
            if (linea.trim().isEmpty() || linea.trim().startsWith("#")) continue;
            try {
                List<String> c = separar(linea);
                if (c.get(0).equals("TABLE")) {
                    if (c.size() != 3) throw new IllegalArgumentException("Fila TABLE debe tener 3 columnas.");
                    String nombre = c.get(1).trim().toLowerCase(Locale.ROOT);
                    if (tablas.containsKey(nombre)) throw new IllegalArgumentException("Tabla duplicada: " + nombre);
                    List<Campo> campos = new ArrayList<>();
                    for (String f : c.get(2).split(";")) {
                        String[] p = f.split(":", 2);
                        if (p.length != 2) throw new IllegalArgumentException("Definición de campo inválida: " + f);
                        campos.add(new Campo(p[0], TipoDato.valueOf(p[1])));
                    }
                    tablas.put(nombre, new Tabla(nombre, campos));
                } else if (c.get(0).equals("RECORD")) {
                    if (c.size() < 2) throw new IllegalArgumentException("Fila RECORD incompleta.");
                    Tabla t = tablas.get(c.get(1).toLowerCase(Locale.ROOT));
                    if (t == null) throw new IllegalArgumentException("Tabla no definida: " + c.get(1));
                    if (c.size() != t.getCampos().size() + 2)
                        throw new IllegalArgumentException("Cantidad de valores incorrecta para la tabla " + t.getNombre());
                    Registro r = new Registro();
                    for (int i = 0; i < t.getCampos().size(); i++) {
                        Campo campo = t.getCampos().get(i);
                        r.poner(campo.getNombre(), campo.getTipo().convertir(c.get(i + 2)));
                    }
                    t.insertar(r);
                } else throw new IllegalArgumentException("Tipo de fila desconocido: " + c.get(0));
            } catch (Exception ex) {
                throw new IOException("CSV inválido en línea " + (numero + 1) + ": " + ex.getMessage(), ex);
            }
        }
        return tablas;
    }

    public void guardar(LinkedHashMap<String, Tabla> tablas) throws IOException {
        Path absoluto = archivo.toAbsolutePath();
        Path padre = absoluto.getParent();
        if (padre != null) Files.createDirectories(padre);
        Path temporal = Paths.get(archivo.toString() + ".tmp");
        try {
            try (BufferedWriter out = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
                out.write("# MiniDB_AVL CSV v1"); out.newLine();
                for (Tabla t : tablas.values()) {
                    StringJoiner esquema = new StringJoiner(";");
                    for (Campo c : t.getCampos()) esquema.add(c.getNombre() + ":" + c.getTipo());
                    escribir(out, Arrays.asList("TABLE", t.getNombre(), esquema.toString()));
                    for (Registro r : t.listar()) {
                        List<String> fila = new ArrayList<>(); fila.add("RECORD"); fila.add(t.getNombre());
                        for (Campo c : t.getCampos()) fila.add(String.valueOf(r.obtener(c.getNombre())));
                        escribir(out, fila);
                    }
                }
            }
            try {
                Files.move(temporal, archivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporal, archivo, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private void escribir(BufferedWriter out, List<String> campos) throws IOException {
        for (int i = 0; i < campos.size(); i++) {
            if (i > 0) out.write(',');
            String s = campos.get(i);
            out.write('"'); out.write(s.replace("\"", "\"\"")); out.write('"');
        }
        out.newLine();
    }

    private List<String> separar(String linea) {
        List<String> resultado = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreComillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char ch = linea.charAt(i);
            if (ch == '"') {
                if (entreComillas && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    campo.append('"'); i++;
                } else entreComillas = !entreComillas;
            } else if (ch == ',' && !entreComillas) {
                resultado.add(campo.toString()); campo.setLength(0);
            } else campo.append(ch);
        }
        if (entreComillas) throw new IllegalArgumentException("Comillas CSV sin cerrar.");
        resultado.add(campo.toString());
        return resultado;
    }
}
