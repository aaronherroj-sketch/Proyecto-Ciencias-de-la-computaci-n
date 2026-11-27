package minidb.motor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Importa y ejecuta archivos de script SQL. El análisis de cada sentencia lo hace {@link Interprete}. */
public class EjecutorScript {
    private final Interprete interprete;

    public EjecutorScript(GestorBD gestor) { this.interprete = new Interprete(gestor); }

    public List<String> ejecutarArchivo(Path archivo) throws IOException {
        String contenido = new String(Files.readAllBytes(archivo), StandardCharsets.UTF_8);
        List<String> resultados = new ArrayList<>();
        int numero = 0;
        for (String sentencia : Interprete.separarSentencias(contenido)) {
            numero++;
            try { resultados.add(interprete.ejecutar(sentencia, false)); }
            catch (Exception ex) {
                throw new IOException("Error en la sentencia " + numero + ": " + ex.getMessage(), ex);
            }
        }
        return resultados;
    }
}
