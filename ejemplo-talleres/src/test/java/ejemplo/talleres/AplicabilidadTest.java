package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * ADR 0014 · control 8.25 (ciclo de desarrollo seguro). La declaración de aplicabilidad
 * ({@code docs/seguridad/aplicabilidad.md}) no puede quedar desactualizada:
 * <ul>
 *   <li>están los diez controles del ciclo, 8.25 a 8.34, una vez cada uno;</li>
 *   <li>cada control que aplica nombra al menos un ADR y una evidencia, y todos existen;</li>
 *   <li>cada prueba nombrada como evidencia menciona el número de su control: la traza va en los dos sentidos;</li>
 *   <li>un control que no aplica dice por qué.</li>
 * </ul>
 */
class AplicabilidadTest {

    static final Path REPO = Path.of("..");
    static final Path DECLARACION = Path.of("docs/seguridad/aplicabilidad.md");
    static final Path PRUEBAS = Path.of("src/test/java");

    record Fila(String control, String aplica, String justificacion, List<String> adrs, List<String> evidencias) {}

    static final Pattern FILA = Pattern.compile("^\\|\\s*(8\\.\\d\\d)\\s*\\|(.*)\\|\\s*$", Pattern.MULTILINE);
    static final Pattern ENLACE = Pattern.compile("\\]\\(([^)]+)\\)");
    static final Pattern CODIGO = Pattern.compile("`([^`]+)`");

    @Test
    void estanLosDiezControlesDelCicloUnaVezCadaUno() throws IOException {
        var esperados = IntStream.rangeClosed(25, 34).mapToObj(n -> "8." + n).toList();
        assertThat(filas().stream().map(Fila::control).toList()).containsExactlyElementsOf(esperados);
    }

    @Test
    void cadaControlQueAplicaTieneAdrYEvidenciaQueExisten() throws IOException {
        List<String> problemas = new ArrayList<>();
        for (Fila f : filas()) {
            if (f.aplica().equals("No")) {
                continue;
            }
            if (f.adrs().isEmpty() || f.evidencias().isEmpty()) {
                problemas.add(f.control() + ": sin ADR o sin evidencia");
            }
            for (String adr : f.adrs()) {
                if (!Files.isRegularFile(DECLARACION.getParent().resolve(adr).normalize())) {
                    problemas.add(f.control() + ": no existe " + adr);
                }
            }
            for (String evidencia : f.evidencias()) {
                if (esPrueba(evidencia)) {
                    Optional<Path> clase = prueba(evidencia);
                    if (clase.isEmpty()) {
                        problemas.add(f.control() + ": no existe la prueba " + evidencia);
                    } else if (!Files.readString(clase.get()).contains(f.control())) {
                        problemas.add(f.control() + ": " + evidencia + " no menciona el control");
                    }
                } else if (!Files.exists(REPO.resolve(evidencia))) {
                    problemas.add(f.control() + ": no existe " + evidencia);
                }
            }
        }
        assertThat(problemas).isEmpty();
    }

    @Test
    void cadaControlQueNoAplicaDicePorQue() throws IOException {
        assertThat(filas()).filteredOn(f -> f.aplica().equals("No"))
                .allSatisfy(f -> assertThat(f.justificacion()).hasSizeGreaterThan(40));
    }

    @Test
    void laColumnaAplicaSoloAdmiteSiParcialONo() throws IOException {
        assertThat(filas()).extracting(Fila::aplica).allMatch(a -> a.equals("Sí") || a.equals("Parcial") || a.equals("No"));
    }

    static List<Fila> filas() throws IOException {
        List<Fila> todas = new ArrayList<>();
        Matcher m = FILA.matcher(Files.readString(DECLARACION));
        while (m.find()) {
            String[] celdas = m.group(2).split("\\|", -1);
            // Control | Tema | Aplica | Cómo se cumple | ADR | Evidencia
            var fila = new Fila(m.group(1), celdas[1].trim(), celdas[2].trim(),
                    todos(ENLACE, celdas[3]), todos(CODIGO, celdas[4]));
            todas.add(fila);
        }
        return todas;
    }

    private static List<String> todos(Pattern patron, String texto) {
        List<String> r = new ArrayList<>();
        Matcher m = patron.matcher(texto);
        while (m.find()) {
            r.add(m.group(1));
        }
        return r;
    }

    private static boolean esPrueba(String evidencia) {
        return evidencia.matches("[A-Z]\\w*Test");
    }

    private static Optional<Path> prueba(String nombre) throws IOException {
        try (Stream<Path> archivos = Files.walk(PRUEBAS)) {
            return archivos.filter(p -> p.getFileName().toString().equals(nombre + ".java")).findFirst();
        }
    }
}
