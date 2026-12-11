package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * ADR 0002. El SQL de un módulo (los bloques de texto «"""» de su código) solo nombra su propio esquema.
 * Los demás conceptos se consultan por su API, nunca por sus tablas. Control 8.27: cada módulo toca solo su estado
 * (mínimo alcance).
 */
class SqlNoCruzaEsquemasTest {

    static final Set<String> ESQUEMAS = Set.of("catalogo", "cupo", "espera", "recordatorio", "motor", "web", "permiso");
    static final Pattern BLOQUE_DE_TEXTO = Pattern.compile("\"\"\"(.*?)\"\"\"", Pattern.DOTALL);
    static final Pattern TABLA_CALIFICADA = Pattern.compile("\\b([a-z_]+)\\.[a-z_]+");

    @ParameterizedTest
    @ValueSource(strings = { "catalogo", "cupo", "espera", "recordatorio", "motor", "web", "permiso" })
    void elSqlDeUnModuloSoloUsaSuEsquema(String modulo) throws IOException {
        List<String> ajenos = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(Path.of("src/main/java/ejemplo/talleres", modulo))) {
            for (Path archivo : archivos.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher bloque = BLOQUE_DE_TEXTO.matcher(Files.readString(archivo));
                while (bloque.find()) {
                    Matcher tabla = TABLA_CALIFICADA.matcher(bloque.group(1));
                    while (tabla.find()) {
                        String esquema = tabla.group(1);
                        if (ESQUEMAS.contains(esquema) && !esquema.equals(modulo)) {
                            ajenos.add(archivo.getFileName() + ": " + tabla.group());
                        }
                    }
                }
            }
        }
        assertThat(ajenos).as("SQL que nombra el esquema de otro módulo").isEmpty();
    }
}
