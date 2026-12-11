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

import org.junit.jupiter.api.Test;

/**
 * ADR 0014 · control 8.31 (separación de ambientes) y 8.28. Ningún ambiente tiene sus credenciales en el código: cada
 * una llega por una variable de entorno del ambiente que la usa, y sin valor por omisión que sirva en otro.
 */
class SinSecretosEnElRepositorioTest {

    static final Path EJEMPLO = Path.of(".");

    /** Una propiedad cuyo nombre sugiere un secreto. */
    static final Pattern PROPIEDAD_SECRETA = Pattern.compile(
            "^\\s*([\\w.-]*(password|clave|secret|token|key)[\\w.-]*)\\s*[:=]\\s*(.*)$",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

    /** Solo se acepta una variable de entorno sin valor por omisión: {@code ${VARIABLE}}. */
    static final Pattern VARIABLE_SIN_OMISION = Pattern.compile("^\\$\\{[A-Z0-9_]+}\\s*(#.*)?$");

    static final Set<String> EXTENSIONES_DE_LLAVES = Set.of(".pem", ".key", ".p12", ".pfx", ".jks", ".keystore");

    /** Un JWT literal: encabezado y cuerpo en Base64URL que empiezan con «{"». */
    static final Pattern JWT = Pattern.compile("eyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}");

    @Test
    void laConfiguracionNoTraeSecretosNiValoresPorOmision() throws IOException {
        List<String> hallazgos = new ArrayList<>();
        for (Path archivo : archivos(p -> p.getFileName().toString().matches("application.*\\.(ya?ml|properties)"))) {
            Matcher m = PROPIEDAD_SECRETA.matcher(Files.readString(archivo));
            while (m.find()) {
                if (!VARIABLE_SIN_OMISION.matcher(m.group(3).trim()).matches()) {
                    hallazgos.add(archivo + ": " + m.group(1) + " = " + m.group(3).trim());
                }
            }
        }
        assertThat(hallazgos).as("propiedades secretas con valor escrito en el repositorio").isEmpty();
    }

    @Test
    void noHayArchivosDeLlavesNiDeVariables() throws IOException {
        var llaves = archivos(p -> {
            String nombre = p.getFileName().toString().toLowerCase();
            return nombre.equals(".env") || nombre.startsWith(".env.")
                    || EXTENSIONES_DE_LLAVES.stream().anyMatch(nombre::endsWith);
        });
        assertThat(llaves).isEmpty();
    }

    @Test
    void noHayTokensEscritosEnElCodigo() throws IOException {
        List<String> hallazgos = new ArrayList<>();
        for (Path archivo : archivos(p -> p.toString().matches(".*\\.(java|ya?ml|properties|sql|md|json)$"))) {
            if (JWT.matcher(Files.readString(archivo)).find()) {
                hallazgos.add(archivo.toString());
            }
        }
        assertThat(hallazgos).isEmpty();
    }

    private static List<Path> archivos(java.util.function.Predicate<Path> filtro) throws IOException {
        try (Stream<Path> todos = Files.walk(EJEMPLO)) {
            return todos.filter(Files::isRegularFile)
                    .filter(p -> !p.startsWith(EJEMPLO.resolve("target")) && !p.toString().contains("node_modules"))
                    .filter(filtro)
                    .toList();
        }
    }
}
