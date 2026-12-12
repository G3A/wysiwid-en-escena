package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * ADR 0010 · control 8.32 (gestión de cambios). Una migración ya publicada no se edita: el cambio va en una migración
 * nueva. {@code src/test/resources/migraciones.sha256} guarda la huella de cada una; si alguien edita una, esta prueba
 * falla antes de que Flyway la encuentre distinta en un ambiente.
 *
 * <p>Al agregar una migración, se agrega su línea con {@code sha256sum} (ver ADR 0010).
 */
class MigracionesInmutablesTest {

    static final Path MIGRACIONES = Path.of("src/main/resources/db/migration");
    static final Path HUELLAS = Path.of("src/test/resources/migraciones.sha256");

    @Test
    void cadaMigracionConservaLaHuellaConQueSePublico() throws IOException {
        assertThat(actuales()).as("huellas de las migraciones (izquierda: actual)").isEqualTo(registradas());
    }

    private static Map<String, String> registradas() throws IOException {
        return Files.readAllLines(HUELLAS).stream()
                .filter(l -> !l.isBlank() && !l.startsWith("#"))
                .map(l -> l.split("\\s+\\*?", 2))
                .collect(Collectors.toMap(p -> p[1].trim(), p -> p[0], (a, b) -> a, TreeMap::new));
    }

    private static Map<String, String> actuales() throws IOException {
        try (Stream<Path> archivos = Files.walk(MIGRACIONES)) {
            Map<String, String> r = new TreeMap<>();
            for (Path p : archivos.filter(x -> x.toString().endsWith(".sql")).toList()) {
                r.put(MIGRACIONES.relativize(p).toString().replace('\\', '/'), sha256(p));
            }
            return r;
        }
    }

    private static String sha256(Path archivo) throws IOException {
        try {
            // Fines de línea LF, como en el repositorio: un checkout con CRLF no cambia la huella.
            byte[] contenido = Files.readString(archivo).replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
