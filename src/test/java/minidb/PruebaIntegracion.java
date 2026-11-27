package minidb;

import minidb.arbol.ArbolAVL;
import minidb.modelo.Registro;
import minidb.motor.GestorBD;
import minidb.motor.EjecutorScript;
import minidb.persistencia.Persistencia;
import minidb.interfaz.Repl;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Batería de integración y regresión ejecutable sin dependencias externas. */
public class PruebaIntegracion {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("minidb-test");
        Path csv = dir.resolve("prueba.csv");
        GestorBD db = new GestorBD(new Persistencia(csv));
        db.cargar();

        db.crearTabla("personas", "id:INT, nombre:TEXT, edad:INT, promedio:REAL, activo:BOOLEAN");
        insertar(db, 30, "Ana, Pérez", 20, 4.5, true);
        insertar(db, 20, "Luis", 22, 3.8, true);
        insertar(db, 10, "Sara", 19, 4.2, false);

        comprobar(db.buscar("personas", 20) != null, "búsqueda AVL por clave");
        comprobar(db.rango("personas", 10, 20).size() == 2, "rango AVL por id");
        comprobar(db.buscarPorCampo("personas", "nombre", "Ana, Pérez").size() == 1, "igualdad por campo TEXT con coma");
        comprobar(db.rangoPorCampo("personas", "edad", "19", "20").size() == 2, "rango por campo INT no indexado");
        comprobar(db.buscarPorCondicion("personas", "promedio", ">=", "4.2", null).size() == 2, "comparación por REAL");
        comprobar(db.buscarPorCondicion("personas", "activo", "=", "true", null).size() == 2, "igualdad por BOOLEAN");

        try {
            insertar(db, 20, "Duplicado", 30, 1.0, true);
            throw new AssertionError("Debió rechazar ID duplicado");
        } catch (IllegalArgumentException esperado) { }

        Map<String, String> cambio = new LinkedHashMap<>(); cambio.put("edad", "21");
        comprobar(db.actualizarPorCondicion("personas", "nombre", "=", "Ana, Pérez", null, cambio) == 1,
                "actualización por igualdad");
        comprobar(db.buscar("personas", 30).obtener("edad").equals(21), "valor actualizado");

        Map<String, String> cambioMasivo = new LinkedHashMap<>(); cambioMasivo.put("activo", "false");
        comprobar(db.actualizarPorCondicion("personas", "edad", "BETWEEN", "20", "22", cambioMasivo) == 2,
                "actualización masiva por rango");
        comprobar(db.buscarPorCampo("personas", "activo", "false").size() == 3, "valores actualizados en lote");

        try {
            Map<String, String> invalido = new LinkedHashMap<>(); invalido.put("campo_inexistente", "1");
            db.actualizar("personas", 30, invalido);
            throw new AssertionError("Debió rechazar campo inexistente en UPDATE");
        } catch (IllegalArgumentException esperado) { }
        comprobar(db.buscar("personas", 30).obtener("edad").equals(21), "UPDATE inválido no modifica datos");

        comprobar(db.eliminarPorCondicion("personas", "edad", "<", "20", null) == 1,
                "eliminación por condición");
        comprobar(db.listar("personas").size() == 2, "cantidad tras DELETE por condición");

        GestorBD recuperada = new GestorBD(new Persistencia(csv)); recuperada.cargar();
        comprobar(recuperada.listar("personas").size() == 2, "recuperación CSV");
        comprobar(recuperada.buscar("personas", 30) != null, "reconstrucción del índice AVL");
        comprobar(recuperada.obtenerTabla("personas").getIndice().inOrden().equals(Arrays.asList(20, 30)), "recorrido inorden");

        recuperada.borrarTabla("personas");
        comprobar(!recuperada.listarTablas().contains("personas"), "eliminación de tabla en memoria");
        GestorBD despuesDeEliminar = new GestorBD(new Persistencia(csv)); despuesDeEliminar.cargar();
        comprobar(!despuesDeEliminar.listarTablas().contains("personas"), "persistencia de DROP TABLE tras reiniciar");

        probarCSVCorrupto(dir);
        probarRollbackPersistencia(dir);
        probarDatasetPequeno(dir);
        probarDatasetMediano(dir);
        probarREPL(dir);
        probarValoresEnArbol();
        probarArbolComoAlmacen();
        probarAVL();
        System.out.println("OK: todas las pruebas de integración y regresión finalizaron correctamente.");
    }

    private static void insertar(GestorBD db, int id, String nombre, int edad, double promedio, boolean activo) throws Exception {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("id", String.valueOf(id)); v.put("nombre", nombre); v.put("edad", String.valueOf(edad));
        v.put("promedio", String.valueOf(promedio)); v.put("activo", String.valueOf(activo));
        db.insertar("personas", v);
    }

    private static void probarCSVCorrupto(Path dir) throws Exception {
        Path corrupto = dir.resolve("corrupto.csv");
        String contenido = "# MiniDB_AVL CSV v1\n\"TABLE\",\"personas\",\"id:INT;nombre:TEXT\"\n\"RECORD\",\"personas\",\"no-es-entero\",\"Ana\"\n";
        Files.write(corrupto, contenido.getBytes(StandardCharsets.UTF_8));
        byte[] antes = Files.readAllBytes(corrupto);
        GestorBD db = new GestorBD(new Persistencia(corrupto));
        try { db.cargar(); throw new AssertionError("Debió detectar el CSV corrupto"); }
        catch (IOException esperado) { }
        comprobar(Arrays.equals(antes, Files.readAllBytes(corrupto)), "CSV dañado no se sobrescribe durante la recuperación");
    }



    private static void probarRollbackPersistencia(Path dir) throws Exception {
        Path destino = dir.resolve("bloqueado.csv");
        GestorBD db = new GestorBD(new Persistencia(destino)); db.cargar();
        db.crearTabla("prueba", "id:INT, nombre:TEXT, edad:INT");
        Map<String, String> inicial = new LinkedHashMap<>();
        inicial.put("id", "1"); inicial.put("nombre", "Inicial"); inicial.put("edad", "20");
        db.insertar("prueba", inicial);
        Files.delete(destino);
        Files.createDirectory(destino);
        Files.write(destino.resolve("proteger.txt"), "no sobrescribir".getBytes(StandardCharsets.UTF_8));

        Map<String, String> nuevo = new LinkedHashMap<>();
        nuevo.put("id", "2"); nuevo.put("nombre", "Nuevo"); nuevo.put("edad", "30");
        try { db.insertar("prueba", nuevo); throw new AssertionError("La escritura bloqueada debía fallar"); }
        catch (IOException esperado) { }
        comprobar(db.buscar("prueba", 2) == null, "rollback de INSERT si falla persistencia");

        Map<String, String> cambio = new LinkedHashMap<>(); cambio.put("edad", "25");
        try { db.actualizarPorCondicion("prueba", "id", "=", "1", null, cambio); throw new AssertionError("La escritura bloqueada debía fallar"); }
        catch (IOException esperado) { }
        comprobar(db.buscar("prueba", 1).obtener("edad").equals(20), "rollback de UPDATE masivo si falla persistencia");

        try { db.eliminarPorCondicion("prueba", "id", "=", "1", null); throw new AssertionError("La escritura bloqueada debía fallar"); }
        catch (IOException esperado) { }
        comprobar(db.buscar("prueba", 1) != null, "rollback de DELETE masivo si falla persistencia");

        try { db.borrarTabla("prueba"); throw new AssertionError("La escritura bloqueada debía fallar"); }
        catch (IOException esperado) { }
        comprobar(db.listarTablas().contains("prueba"), "rollback de DROP TABLE si falla persistencia");
        comprobar(Files.exists(destino.resolve("proteger.txt")), "el archivo de destino bloqueado no se sobrescribe");
    }

    private static void probarDatasetPequeno(Path dir) throws Exception {
        Path csv = dir.resolve("dataset-pequeno.csv");
        GestorBD db = new GestorBD(new Persistencia(csv)); db.cargar();
        new EjecutorScript(db).ejecutarArchivo(Paths.get("datasets", "pequeno.sql"));
        comprobar(db.listar("personas").size() == 2, "importación del dataset pequeño desde script");
        comprobar(db.buscar("personas", 30).obtener("edad").equals(21), "UPDATE del dataset pequeño");
        GestorBD recuperada = new GestorBD(new Persistencia(csv)); recuperada.cargar();
        comprobar(recuperada.listar("personas").size() == 2, "persistencia del dataset pequeño");
    }

    private static void probarDatasetMediano(Path dir) throws Exception {
        Path csv = dir.resolve("dataset-mediano.csv");
        GestorBD db = new GestorBD(new Persistencia(csv)); db.cargar();
        new EjecutorScript(db).ejecutarArchivo(Paths.get("datasets", "mediano.sql"));
        comprobar(db.listar("ventas").size() == 51, "importación y operaciones del dataset mediano");
        comprobar(db.buscar("ventas", 3).obtener("pagada").equals(true), "UPDATE del dataset mediano");
        GestorBD recuperada = new GestorBD(new Persistencia(csv)); recuperada.cargar();
        comprobar(recuperada.listar("ventas").size() == 51, "persistencia del dataset mediano");
    }

    /** Ejecuta comandos escritos como en la consola: CRUD, rangos, errores, multilínea y recuperación tras reiniciar. */
    private static void probarREPL(Path dir) throws Exception {
        Path csv = dir.resolve("repl.csv");
        String comandos = String.join("\n",
            "CREATE TABLE alumnos (id INT, nombre TEXT, nota REAL, activo BOOLEAN);",
            "INSERT INTO alumnos VALUES (3, 'Carlos', 3.5, true)",
            "insert into alumnos values (1, 'Ana, M', 4.8, true);",
            "INSERT INTO alumnos VALUES (2, 'Beto', 2.9, false);",
            "INSERT INTO alumnos VALUES (2, 'Repetido', 1.0, false);",
            "SELECT * FROM alumnos WHERE id = 2;",
            "SELECT * FROM alumnos WHERE id BETWEEN 1 AND 2;",
            "SELECT * FROM alumnos WHERE nota >= 3.5;",
            "UPDATE alumnos SET nota = 4.0, activo = true WHERE nombre = 'Beto';",
            "UPDATE alumnos SET nota = 1.0;",
            "DELETE FROM alumnos WHERE nota < 4.0;",
            "SELECT * FROM alumnos;",
            "INSERT INTO alumnos VALUES (9,",
            "  'Multilinea', 5.0, true);",
            "TREE alumnos",
            "DESCRIBE alumnos",
            "SELECT * FROM noexiste;",
            "EXIT");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        GestorBD db = new GestorBD(new Persistencia(csv)); db.cargar();
        new Repl(db, new ByteArrayInputStream(comandos.getBytes(StandardCharsets.UTF_8)),
                 new PrintStream(buffer, true, "UTF-8")).iniciar();
        String out = buffer.toString("UTF-8");

        comprobar(out.contains("Tabla creada: alumnos"), "REPL: CREATE TABLE (acepta 'campo TIPO')");
        comprobar(out.contains("Error: La clave primaria 2 ya existe."), "REPL: rechaza id duplicado y sigue funcionando");
        comprobar(out.contains("(1 fila(s))") && out.contains("(2 fila(s))"), "REPL: SELECT por id, BETWEEN y comparación");
        comprobar(out.contains("Registros actualizados: 1"), "REPL: UPDATE con varios SET");
        comprobar(out.contains("requieren cláusula WHERE"), "REPL: UPDATE sin WHERE es rechazado");
        comprobar(out.contains("Registros eliminados: 1"), "REPL: DELETE con operador <");
        comprobar(out.contains("Error: No existe la tabla 'noexiste'."), "REPL: error de tabla inexistente");
        comprobar(out.contains("[h="), "REPL: TREE muestra el AVL");
        comprobar(out.contains("Hasta pronto."), "REPL: EXIT");

        GestorBD reinicio = new GestorBD(new Persistencia(csv)); reinicio.cargar();
        comprobar(reinicio.listar("alumnos").size() == 3, "REPL: recuperación tras reinicio");
        comprobar(reinicio.buscar("alumnos", 9) != null, "REPL: sentencia multilínea persistida");
        comprobar(reinicio.buscar("alumnos", 2).obtener("nota").equals(4.0), "REPL: UPDATE persistido");
        comprobar(reinicio.buscar("alumnos", 3) == null, "REPL: DELETE persistido");
        comprobar(reinicio.obtenerTabla("alumnos").cantidad() == reinicio.obtenerTabla("alumnos").getIndice().inOrden().size()
                && reinicio.obtenerTabla("alumnos").getIndice().esValido(), "contador y AVL consistentes tras reiniciar");
    }

    /** El AVL es el único almacenamiento: cada nodo guarda su registro y las operaciones por id se resuelven en el árbol. */
    private static void probarArbolComoAlmacen() throws Exception {
        minidb.modelo.Tabla t = new minidb.modelo.Tabla("t", minidb.utilidades.Validador.analizarEsquema("id:INT, v:INT"));
        Random random = new Random(7);
        TreeSet<Integer> ref = new TreeSet<>();
        for (int i = 0; i < 3000; i++) {
            int id = random.nextInt(400);
            Registro r = new Registro(); r.poner("id", id); r.poner("v", i);
            if (random.nextBoolean()) {
                try { t.insertar(r); comprobar(ref.add(id), "insertó una clave nueva"); }
                catch (IllegalArgumentException dup) { comprobar(ref.contains(id), "rechazó solo claves existentes"); }
            } else {
                try { t.eliminar(id); comprobar(ref.remove(id), "eliminó una clave existente"); }
                catch (IllegalArgumentException no) { comprobar(!ref.contains(id), "rechazó solo claves inexistentes"); }
            }
            comprobar((t.obtener(id) != null) == ref.contains(id), "obtener coincide con el AVL");
        }
        comprobar(t.getIndice().inOrden().equals(new ArrayList<>(ref)), "inorden del AVL = claves vigentes");
        comprobar(t.cantidad() == ref.size(), "contador de registros = claves vigentes");
        comprobar(t.getIndice().esValido(), "invariantes AVL tras 3000 operaciones sobre la tabla");
        for (int id : ref) comprobar(t.obtener(id) != null && (Integer) t.obtener(id).obtener("id") == id, "el nodo guarda su registro");
    }

    /** El árbol asocia clave -> valor: obtener, actualizar, rango de valores y tamaño. */
    private static void probarValoresEnArbol() {
        ArbolAVL<String> a = new ArbolAVL<>();
        for (int k : new int[]{50, 20, 70, 10, 30, 60, 80, 25, 35, 5}) a.insertar(k, "v" + k);
        comprobar(a.tamano() == 10 && a.esValido(), "tamaño y validez tras insertar");
        comprobar("v30".equals(a.obtener(30)) && a.obtener(99) == null, "obtener devuelve el valor de la clave");
        comprobar(!a.insertar(30, "otro") && "v30".equals(a.obtener(30)) && a.tamano() == 10, "clave repetida no se inserta ni cambia el valor");
        comprobar(a.actualizar(30, "nuevo") && "nuevo".equals(a.obtener(30)) && !a.actualizar(99, "x"), "actualizar el valor de una clave");
        comprobar(a.valoresRango(20, 50).equals(Arrays.asList("v20", "v25", "nuevo", "v35", "v50")), "rango devuelve valores en orden");
        comprobar(a.eliminar(20) && !a.eliminar(20) && a.obtener(20) == null && a.tamano() == 9 && a.esValido(), "eliminar nodo con dos hijos conserva los valores restantes");
        comprobar("v25".equals(a.obtener(25)) && "v10".equals(a.obtener(10)), "los valores de otros nodos siguen asociados a su clave");
        ArbolAVL<Integer> b = new ArbolAVL<>();
        for (int i = 1; i <= 1023; i++) b.insertar(i);
        comprobar(b.altura() == 10 && b.esValido(), "1023 claves ascendentes producen un árbol perfecto de altura 10");
        comprobar(new ArbolAVL<Integer>().esValido() && new ArbolAVL<Integer>().estaVacio(), "árbol vacío es válido");
    }

    private static void probarAVL() {
        ArbolAVL<Integer> arbol = new ArbolAVL<>();
        TreeSet<Integer> referencia = new TreeSet<>();
        Random random = new Random(20261126);
        for (int i = 0; i < 5000; i++) {
            int clave = random.nextInt(2000) - 1000;
            if (random.nextBoolean()) { arbol.insertar(clave); referencia.add(clave); }
            else { arbol.eliminar(clave); referencia.remove(clave); }
            comprobar(arbol.inOrden().equals(new ArrayList<>(referencia)), "AVL mantiene orden y claves en operación " + i);
            comprobar(arbol.esValido(), "invariantes AVL (orden, alturas, balance) en operación " + i);
            Matcher m = Pattern.compile("FE=(-?\\d+)").matcher(arbol.representar());
            while (m.find()) {
                int fe = Integer.parseInt(m.group(1));
                comprobar(Math.abs(fe) <= 1, "AVL mantiene balance en operación " + i);
            }
        }
    }

    private static void comprobar(boolean condicion, String caso) {
        if (!condicion) throw new AssertionError("Falló: " + caso);
    }
}
