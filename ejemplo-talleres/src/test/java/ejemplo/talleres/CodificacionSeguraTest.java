package ejemplo.talleres;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/**
 * ADR 0014 · control 8.28 (codificación segura). Las reglas del estándar de codificación que se pueden comprobar sin
 * ejecutar la aplicación. El análisis estático de {@code mvn verify} (SpotBugs con Find Security Bugs) cubre el resto.
 */
class CodificacionSeguraTest {

    static final Path FUENTES = Path.of("src/main/java");

    static final JavaClasses CODIGO = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("ejemplo.talleres");

    /** El primer argumento de una consulta: un texto literal o un bloque de texto, y nada pegado a él con «+». */
    static final Pattern CONSULTA = Pattern.compile(
            "create(?:Native)?Query\\(\\s*(\"\"\"[\\s\\S]*?\"\"\"|\"(?:[^\"\\\\]|\\\\.)*\")?\\s*([^,)\\s]?)");

    /** Inyección SQL: toda consulta es un texto fijo; los valores van como parámetros. */
    @Test
    void ningunaConsultaSeArmaConcatenandoTexto() throws IOException {
        List<String> armadas = new ArrayList<>();
        for (Path archivo : javas()) {
            Matcher m = CONSULTA.matcher(Files.readString(archivo));
            while (m.find()) {
                if (m.group(1) == null || "+".equals(m.group(2))) {
                    armadas.add(archivo.getFileName() + ": " + m.group().lines().findFirst().orElse(""));
                }
            }
        }
        assertThat(armadas).as("consultas que no son un texto fijo").isEmpty();
    }

    /** Deserializar objetos Java o lanzar procesos abre la puerta a ejecutar código ajeno. */
    @Test
    void sinDeserializacionNativaNiProcesosDelSistema() {
        noClasses().should().dependOnClassesThat().areAssignableTo(ObjectInputStream.class)
                .orShould().dependOnClassesThat().areAssignableTo(ProcessBuilder.class)
                .orShould().callMethod(Runtime.class, "exec", String.class)
                .because("control 8.28: no se ejecuta lo que llega de afuera")
                .check(CODIGO);
    }

    /** Ni algoritmos de resumen débiles ni aleatorios predecibles donde importa el secreto. */
    @Test
    void sinCriptografiaDebil() throws IOException {
        Pattern debil = Pattern.compile("MessageDigest\\.getInstance\\(\"(MD5|SHA-?1)\"\\)|new Random\\(");
        List<String> hallazgos = new ArrayList<>();
        for (Path archivo : javas()) {
            Matcher m = debil.matcher(Files.readString(archivo));
            while (m.find()) {
                hallazgos.add(archivo.getFileName() + ": " + m.group());
            }
        }
        assertThat(hallazgos).isEmpty();
    }

    /** Un error interno no se le muestra al cliente: ni trazas en la salida ni detalle de la excepción en la respuesta. */
    @Test
    void lasExcepcionesNoSeImprimenNiSeDevuelven() throws IOException {
        List<String> hallazgos = new ArrayList<>();
        for (Path archivo : javas()) {
            String texto = Files.readString(archivo);
            if (texto.contains(".printStackTrace(") || texto.contains("body(e.getMessage()")) {
                hallazgos.add(archivo.getFileName().toString());
            }
        }
        assertThat(hallazgos).isEmpty();
    }

    private static List<Path> javas() throws IOException {
        try (Stream<Path> archivos = Files.walk(FUENTES)) {
            return archivos.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }
}
