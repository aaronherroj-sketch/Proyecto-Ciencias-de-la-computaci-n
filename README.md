MiniDB_AVL — Gestor de bases de datos en Java
Aplicación educativa de gestión de bases de datos relacionales, desarrollada en Java 11 o superior. Incluye tres formas de uso: interfaz gráfica Swing (por defecto), consola de comandos (REPL SQL-like) y menú numérico de consola. Ambas utilizan el mismo motor, árbol AVL y persistencia CSV. El motor está organizado por módulos e implementa un árbol AVL propio para indexar la clave primaria `id:INT`.
1. Ejecución
Windows
Ejecuta `ejecutar.bat` o `ejecutar_gui.bat` para compilar y abrir directamente la interfaz gráfica Swing.
Ejecuta `ejecutar_consola.bat` para abrir el REPL de comandos (`minidb>`).
Ejecuta `ejecutar_menu.bat` para abrir el menú numérico de consola (la opción 14 abre también la interfaz gráfica).
Ejecuta `probar.bat` para compilar el proyecto y ejecutar las pruebas automatizadas.
Se requiere tener instalado un JDK 11 o superior y que `javac` y `java` estén disponibles en el `PATH`.
NetBeans
Abre la carpeta `MiniDB_AVL_Modular` como proyecto Java o Maven.
Configura `minidb.Main` como clase principal. Por defecto inicia la interfaz gráfica. Argumentos: `--console` (REPL de comandos), `--menu` (menú numérico), `--gui`.
Ejecuta el proyecto.
Compilación manual
Desde la carpeta raíz del proyecto:
```bash
javac -encoding UTF-8 -d out $(find src/main/java -name "*.java")
java -cp out minidb.Main          # Interfaz gráfica (predeterminada)
java -cp out minidb.Main --console # REPL de comandos
java -cp out minidb.Main --menu    # Menú numérico
```
En Windows PowerShell, si no tienes `find`:
```powershell
Get-ChildItem -Recurse src/main/java -Filter *.java | ForEach-Object { $_.FullName } > fuentes.txt
javac -encoding UTF-8 -d out @fuentes.txt
java -cp out minidb.Main          # Interfaz gráfica (predeterminada)
java -cp out minidb.Main --console # REPL de comandos
java -cp out minidb.Main --menu    # Menú numérico
```
2. Consola de comandos (REPL)
`java -cp out minidb.Main --console` abre un bucle leer-evaluar-imprimir: escribes un comando, se ejecuta y ves el resultado. El `;` final es opcional y una sentencia con paréntesis o comillas abiertas continúa en la línea siguiente. Los datos se guardan en `data/minidb.csv` tras cada modificación y se recuperan al reiniciar.
```
minidb> CREATE TABLE alumnos (id:INT, nombre:TEXT, nota:REAL, activo:BOOLEAN);
Tabla creada: alumnos
minidb> INSERT INTO alumnos VALUES (1, 'Ana', 4.8, true);
Registro insertado en alumnos
minidb> INSERT INTO alumnos VALUES (2, 'Beto', 2.9, false);
minidb> SELECT * FROM alumnos WHERE nota >= 3;
id | nombre | nota | activo
---+--------+------+-------
1  | Ana    | 4.8  | true
(1 fila(s))
minidb> UPDATE alumnos SET nota = 4.0, activo = true WHERE nombre = 'Beto';
Registros actualizados: 1
minidb> DELETE FROM alumnos WHERE nota < 4.5;
Registros eliminados: 1
minidb> TREE alumnos
minidb> SOURCE datasets/mediano.sql
minidb> EXIT
```
Comando	Descripción
`CREATE TABLE t (id:INT, campo:TIPO, ...)`	Crea un espacio. También se acepta `campo TIPO`. La 1.ª columna debe ser `id:INT`.
`DROP TABLE t`	Elimina el espacio.
`SHOW TABLES` / `DESCRIBE t`	Lista tablas / muestra el esquema.
`INSERT INTO t VALUES (v1, v2, ...)`	Inserta un registro (los valores van en el orden del esquema).
`SELECT * FROM t [WHERE cond]`	Consulta; sin `WHERE` devuelve todo en orden de `id` (inorden del AVL).
`UPDATE t SET c1 = v1 [, c2 = v2] WHERE cond`	Actualiza uno o varios registros.
`DELETE FROM t WHERE cond`	Elimina por clave o por condición.
`TREE t`	Muestra el árbol AVL con alturas y factores de equilibrio.
`SOURCE ruta.sql`	Ejecuta un script (por ejemplo, los datasets).
`HELP` / `EXIT`	Ayuda / salir.
Condición `cond` (una sola): `campo = valor`, `!=` (o `<>`), `>`, `>=`, `<`, `<=`, o `campo BETWEEN a AND b`. `id = n` y los rangos sobre `id` usan el índice AVL; el resto recorre la tabla. `UPDATE` y `DELETE` exigen `WHERE` y no se puede modificar `id`. Los errores se muestran como `Error: ...` y el REPL sigue activo.
3. Menú numérico y GUI
Menú numérico de consola
Al ejecutar `ejecutar_menu.bat` o `minidb.Main --menu`, el menú principal aparece inmediatamente. La opción 14 abre la interfaz gráfica Swing y deja la consola disponible. Permite crear y listar tablas, insertar registros, consultar todos los registros o buscar por ID/campo, actualizar y eliminar registros, eliminar tablas, consultar rangos, visualizar el árbol AVL, filtrar mediante operadores (=, !=, >, >=, <, <= y BETWEEN), actualizar y eliminar registros por condición e importar scripts SQL mediante la ruta del archivo. Los errores se presentan con mensajes claros y el menú vuelve a mostrarse después de cada operación.
Interfaz gráfica Swing
Crear tablas indicando nombre, columnas y tipos de datos.
Consultar el esquema y seleccionar las tablas existentes.
Eliminar una tabla completa con confirmación.
Insertar registros, actualizar o eliminar el registro seleccionado.
Buscar por clave primaria `id` o por igualdad en cualquier campo.
Filtrar por `=`, `!=`, `>`, `>=`, `<`, `<=` y `BETWEEN`.
Consultar rangos inclusivos sobre campos `INT`, `REAL` y `TEXT`.
Actualizar varios registros que cumplan una condición, con confirmación.
Eliminar varios registros que cumplan una condición, con confirmación.
Restaurar la visualización completa con Ver todos.
Inspeccionar la estructura del árbol AVL en una ventana aparte, como un árbol de texto indentado (ramas `├──` / `└──`) que muestra la clave, la altura (`h`) y el factor de equilibrio (`FE`) de cada nodo.
Importar scripts `.sql` desde un selector de archivos. La importación permite ejecutar los datasets incluidos.
La interfaz valida los tipos y nombres de campos y muestra los errores sin cerrar la aplicación. Las operaciones confirmadas se guardan automáticamente.
4. Esquema y tipos
La primera columna de cada tabla debe ser `id:INT`, que funciona como clave primaria única y se indexa en el AVL. Los tipos disponibles son:
`INT`: números enteros.
`REAL`: números decimales finitos.
`TEXT`: texto; admite comas y comillas escapadas en CSV, pero no saltos de línea.
`BOOLEAN`: únicamente `true` o `false`.
Ejemplo de esquema: `id:INT, nombre:TEXT, edad:INT, promedio:REAL, activo:BOOLEAN`.
5. Importar datasets
Los archivos `datasets/pequeno.sql`, `datasets/mediano.sql` y los cuatro scripts de demostración (`01_estudiantes.sql`, `02_productos.sql`, `03_videojuegos.sql` y `DEMOSTRACION_3_TABLAS.sql`) se pueden cargar desde Importar script SQL en la interfaz gráfica desde el comando `SOURCE ruta.sql` del REPL o desde la opción 10 del menú. El script combinado crea tres tablas con 30 registros cada una. Selecciona el archivo y confirma la importación. El importador usa el mismo intérprete que el REPL (`motor.Interprete`), por lo que reconoce todos los comandos de la sección 2. Las líneas que empiezan con `--` son comentarios.
Cada sentencia de modificación se valida y persiste individualmente. Si una sentencia falla, el mensaje indica el número de sentencia; las sentencias anteriores que ya se confirmaron permanecen guardadas.
6. Arquitectura
`interfaz.VentanaPrincipal`: interfaz gráfica y diálogos.
`interfaz.Repl`: consola de comandos (REPL); lee líneas y las envía al intérprete.
`motor.Interprete`: parser/intérprete de comandos SQL-like; traduce cada sentencia a llamadas a `GestorBD`.
`interfaz.Consola`: menú numérico de consola; usa el mismo `GestorBD`.
`interfaz.PanelArbolAVL`: ventana que muestra el árbol AVL como texto indentado con la clave, la altura y el factor de equilibrio de cada nodo (la misma salida que el comando `TREE`).
`motor.GestorBD`: reglas de negocio, consultas, operaciones CRUD y coordinación de persistencia.
`motor.MotorCRUD`: fachada para operaciones CRUD básicas.
`motor.EjecutorScript`: lee archivos `.sql` y ejecuta cada sentencia con el `Interprete`.
`modelo`: tablas, registros, campos y tipos.
`arbol.ArbolAVL`, `NodoAVL`: implementación propia del índice.
`persistencia.Persistencia`: lectura y escritura CSV.
`utilidades.Validador`: análisis y validación de esquemas.
7. Árbol AVL e invariantes
Cada nodo almacena una clave entera distinta. Las claves del subárbol izquierdo son menores y las del derecho mayores. La altura se actualiza después de cada modificación. El factor de equilibrio es `altura(izquierdo) - altura(derecho)` y debe pertenecer a `{-1, 0, 1}`. Las rotaciones LL, RR, LR y RL restauran el balance tras inserciones y eliminaciones. Al iniciar, el árbol se reconstruye insertando los registros leídos del CSV.
El AVL (`ArbolAVL<V>`) es el único almacenamiento de cada tabla: la clave de cada nodo es el `id` y su valor es el `Registro` completo. No existe otra estructura (hash, lista) que guarde los registros, así que buscar, insertar (con detección de `id` duplicado), actualizar y eliminar por clave se resuelven siempre dentro del árbol en O(log n). `listar` es el recorrido inorden (ordenado por `id`) y el rango por `id` poda subárboles. El método `esValido()` comprueba los tres invariantes (orden BST, alturas correctas y |FE| ≤ 1) y las pruebas lo ejecutan tras cada operación. Las búsquedas por otros campos recorren el árbol completo (O(n)).
8. Persistencia, recuperación y consistencia
El archivo `data/minidb.csv` contiene filas `TABLE` con los esquemas y filas `RECORD` con los registros. Los campos se delimitan con comillas dobles y las comillas internas se duplican. Cada modificación se escribe primero en un archivo temporal y luego se reemplaza el CSV (con movimiento atómico cuando el sistema lo permite).
Al iniciar, se recuperan las tablas y registros y se reconstruye el índice AVL. Si el CSV está dañado, la aplicación muestra un error y no inicia ni sobrescribe el archivo. Las operaciones CRUD individuales y las operaciones masivas revierten el estado en memoria si falla la persistencia. No se implementan concurrencia ni transacciones entre múltiples sentencias de un script.
9. Complejidad temporal y espacial
Sea `n` el número de registros de una tabla y `k` el número de resultados:
AVL buscar, insertar y eliminar: `O(log n)` tiempo; `O(log n)` de pila en operaciones recursivas.
Recorrido inorden: `O(n)` tiempo y `O(n)` espacio para la lista resultado.
Rango de `id`: `O(log n + k)` tiempo por poda de subárboles; `O(k)` espacio de salida, más `O(log n)` de pila.
Igualdad o rango sobre campos no indexados: `O(n)` tiempo y `O(k)` espacio de salida.
Mutaciones: `O(log n)` para mantener el índice, más `O(n)` por reescribir el CSV.
Carga y reconstrucción del AVL: `O(n log n)` tiempo y `O(n)` espacio.
Escritura CSV: `O(n)` tiempo.
10. Pruebas
Consulta `pruebas/README.md`. La batería ejecutable `src/test/java/minidb/PruebaIntegracion.java` comprueba CRUD, comandos escritos en el REPL (incluidos errores, sentencias multilínea y recuperación tras reiniciar), consultas, validaciones, rangos, actualizaciones y eliminaciones masivas, recuperación CSV, protección ante CSV dañado, eliminación de tablas, datasets pequeño/mediano e invariantes del AVL.
No se utilizan librerías externas para el árbol AVL ni para el motor.
