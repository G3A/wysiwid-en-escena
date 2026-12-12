package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * ADR 0014 · control 8.33 (información de prueba). Las pruebas crean sus datos al correr (identificadores aleatorios,
 * claves nuevas, una base vacía en un contenedor): no hay copias de datos reales en el repositorio.
 */
class DatosDePruebaSinteticosTest {

    static final Path PRUEBAS = Path.of("src/test");

    /** Un correo electrónico que no es de los dominios reservados para ejemplos (RFC 2606). */
    static final Pattern CORREO_REAL = Pattern.compile(
            "[A-Za-z0-9._%+-]+@(?!example\\.(com|org|net)\\b)[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[a-z]{2,}");

    @Test
    void noHayArchivosDeDatosEnLasPruebas() throws IOException {
        try (Stream<Path> todos = Files.walk(PRUEBAS)) {
            var datos = todos.filter(Files::isRegularFile)
                    .filter(p -> p.toString().matches(".*\\.(sql|csv|tsv|dump|backup|xlsx?|json|xml)$"))
                    .toList();
            assertThat(datos).as("volcados o planillas con datos dentro de src/test").isEmpty();
        }
    }

    @Test
    void noHayCorreosDePersonasReales() throws IOException {
        List<String> hallazgos = new ArrayList<>();
        try (Stream<Path> todos = Files.walk(PRUEBAS)) {
            for (Path archivo : todos.filter(Files::isRegularFile).toList()) {
                Matcher m = CORREO_REAL.matcher(Files.readString(archivo));
                while (m.find()) {
                    hallazgos.add(archivo.getFileName() + ": " + m.group());
                }
            }
        }
        assertThat(hallazgos).isEmpty();
    }

    @Test
    void laBaseDePruebaEsUnContenedorVacioYNoUnaCopia() throws IOException {
        String config = Files.readString(PRUEBAS.resolve("java/ejemplo/talleres/PostgresDePrueba.java"));
        assertThat(config).contains("new PostgreSQLContainer(\"postgres:18\")").doesNotContain("withInitScript");
    }
}
