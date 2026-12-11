package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import ejemplo.talleres.catalogo.Talleres;
import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.espera.ListaDeEspera;
import ejemplo.talleres.permiso.Permisos;
import ejemplo.talleres.recordatorio.Recordatorios;
import ejemplo.talleres.web.Solicitudes;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.annotation.Transactional;

/**
 * ADR 0003. Cada especificación de {@code design/concepts/*.md} (formato de sync-engine, validado aparte con
 * {@code check-design}) coincide con la clase de su concepto:
 * <ul>
 *   <li>las acciones son los métodos públicos y las consultas, los de solo lectura; {@code _x} en la especificación es
 *       {@code x} en Java;</li>
 *   <li>los parámetros tienen los mismos nombres y el mismo orden;</li>
 *   <li>una acción {@code returns ()} sin rechazos es {@code void}; con resultado, un {@code record} con esos campos; con
 *       rechazos, un tipo sellado con un único caso de éxito (esos campos) y un caso sin campos por cada rechazo, cuyo
 *       código es el nombre del caso en MAYÚSCULAS_CON_GUIONES ({@code Agotado} ↔ {@code AGOTADO});</li>
 *   <li>una consulta {@code optional} devuelve {@code Optional}, {@code many} una colección y {@code one} un valor; la
 *       fila son los componentes del registro o, si es un valor simple, un campo con el nombre de la consulta.</li>
 * </ul>
 */
class ConformidadDeEspecificacionesTest {

    record Accion(String nombre, List<String> entradas, List<String> salidas, Set<String> rechazos) {}

    record Consulta(String nombre, List<String> entradas, String cardinalidad, List<String> fila) {}

    static final Pattern FIRMA_ACCION = Pattern.compile("^(\\w+)\\((.*?)\\) : returns \\((.*?)\\)\\s*$");
    static final Pattern RECHAZO = Pattern.compile("^\\s+refuses ([A-Z_]+) \"");
    static final Pattern FIRMA_CONSULTA = Pattern.compile("^_(\\w+)\\((.*?)\\) : (one|optional|many) \\((.*?)\\)\\s*$");

    static Stream<Arguments> conceptos() {
        return Stream.of(
                Arguments.of("Catalogo", Talleres.class),
                Arguments.of("Cupo", Cupos.class),
                Arguments.of("ListaDeEspera", ListaDeEspera.class),
                Arguments.of("Recordatorio", Recordatorios.class),
                Arguments.of("Web", Solicitudes.class),
                Arguments.of("Permiso", Permisos.class));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conceptos")
    void laEspecificacionYElCodigoDicenLoMismo(String concepto, Class<?> clase) throws IOException {
        String md = Files.readString(Path.of("design/concepts", concepto + ".md")).replace("\r\n", "\n");
        assertThat(md).startsWith("# " + concepto + "\n");
        Map<String, Accion> acciones = acciones(bloque(md, "actions"));
        Map<String, Consulta> consultas = consultas(bloque(md, "queries"));

        Map<String, Method> metodosDeAccion = new LinkedHashMap<>();
        Map<String, Method> metodosDeConsulta = new LinkedHashMap<>();
        for (Method m : clase.getDeclaredMethods()) {
            if (Modifier.isPublic(m.getModifiers()) && !m.isSynthetic()) {
                Transactional tx = AnnotatedElementUtils.findMergedAnnotation(m, Transactional.class);
                (tx != null && tx.readOnly() ? metodosDeConsulta : metodosDeAccion).put(m.getName(), m);
            }
        }
        assertThat(metodosDeAccion.keySet()).as("acciones de %s", concepto).isEqualTo(acciones.keySet());
        assertThat(metodosDeConsulta.keySet()).as("consultas de %s", concepto).isEqualTo(consultas.keySet());

        acciones.values().forEach(a -> revisarAccion(concepto, a, metodosDeAccion.get(a.nombre())));
        consultas.values().forEach(q -> revisarConsulta(concepto, q, metodosDeConsulta.get(q.nombre())));
    }

    private static void revisarAccion(String concepto, Accion a, Method m) {
        String donde = concepto + "." + a.nombre();
        assertThat(parametros(m)).as("parámetros de %s", donde).isEqualTo(a.entradas());
        Class<?> tipo = m.getReturnType();
        if (tipo == void.class) {
            assertThat(a.salidas()).as("%s devuelve ()", donde).isEmpty();
            assertThat(a.rechazos()).as("%s no rechaza", donde).isEmpty();
        } else if (tipo.isSealed()) {
            List<Class<?>> casos = Arrays.asList(tipo.getPermittedSubclasses());
            Set<String> codigos = new LinkedHashSet<>();
            List<Class<?>> exitos = new ArrayList<>();
            for (Class<?> caso : casos) {
                String codigo = mayusculasConGuiones(caso.getSimpleName());
                if (a.rechazos().contains(codigo)) {
                    codigos.add(codigo);
                    assertThat(componentes(caso)).as("el rechazo %s de %s no lleva datos", codigo, donde).isEmpty();
                } else {
                    exitos.add(caso);
                }
            }
            assertThat(codigos).as("rechazos de %s", donde).isEqualTo(a.rechazos());
            assertThat(exitos).as("%s tiene un único caso de éxito", donde).hasSize(1);
            assertThat(componentes(exitos.getFirst())).as("campos del éxito de %s", donde).isEqualTo(a.salidas());
        } else {
            assertThat(tipo.isRecord()).as("%s devuelve void, un record o un sellado", donde).isTrue();
            assertThat(componentes(tipo)).as("campos de %s", donde).isEqualTo(a.salidas());
            assertThat(a.rechazos()).as("%s no rechaza", donde).isEmpty();
        }
    }

    private static void revisarConsulta(String concepto, Consulta q, Method m) {
        String donde = concepto + "._" + q.nombre();
        assertThat(parametros(m)).as("parámetros de %s", donde).isEqualTo(q.entradas());
        Class<?> tipo = m.getReturnType();
        String cardinalidad = Optional.class.equals(tipo) ? "optional"
                : Collection.class.isAssignableFrom(tipo) ? "many" : "one";
        assertThat(cardinalidad).as("cardinalidad de %s", donde).isEqualTo(q.cardinalidad());
        Type fila = cardinalidad.equals("one") ? tipo
                : ((ParameterizedType) m.getGenericReturnType()).getActualTypeArguments()[0];
        List<String> campos = fila instanceof Class<?> c && c.isRecord() ? componentes(c) : List.of(q.nombre());
        assertThat(campos).as("fila de %s", donde).isEqualTo(q.fila());
    }

    // ---------------------------------------------------------------- lectura de la especificación

    private static String bloque(String md, String nombre) {
        int i = md.indexOf("```" + nombre + "\n");
        assertThat(i).as("bloque %s", nombre).isGreaterThanOrEqualTo(0);
        int inicio = i + nombre.length() + 4;
        return md.substring(inicio, md.indexOf("```", inicio));
    }

    private static Map<String, Accion> acciones(String bloque) {
        Map<String, Accion> r = new LinkedHashMap<>();
        Accion actual = null;
        for (String linea : bloque.split("\n")) {
            Matcher f = FIRMA_ACCION.matcher(linea);
            Matcher x = RECHAZO.matcher(linea);
            if (f.matches()) {
                actual = new Accion(f.group(1), nombres(f.group(2)), nombres(f.group(3)), new LinkedHashSet<>());
                r.put(actual.nombre(), actual);
            } else if (x.find() && actual != null) {
                actual.rechazos().add(x.group(1));
            }
        }
        return r;
    }

    private static Map<String, Consulta> consultas(String bloque) {
        Map<String, Consulta> r = new LinkedHashMap<>();
        for (String linea : bloque.split("\n")) {
            Matcher f = FIRMA_CONSULTA.matcher(linea);
            if (f.matches()) {
                r.put(f.group(1), new Consulta(f.group(1), nombres(f.group(2)), f.group(3), nombres(f.group(4))));
            }
        }
        return r;
    }

    /** «recurso: Recurso, capacidad: Number» → [recurso, capacidad] */
    private static List<String> nombres(String campos) {
        return campos.isBlank() ? List.of()
                : Arrays.stream(campos.split(",")).map(c -> c.split(":")[0].strip().replace("?", "")).toList();
    }

    // ---------------------------------------------------------------- lectura del código

    private static List<String> parametros(Method m) {
        return Arrays.stream(m.getParameters()).map(java.lang.reflect.Parameter::getName).toList();
    }

    private static List<String> componentes(Class<?> registro) {
        RecordComponent[] rc = registro.getRecordComponents();
        return rc == null ? List.of() : Arrays.stream(rc).map(RecordComponent::getName).toList();
    }

    /** «PorDebajoDeAsignados» → «POR_DEBAJO_DE_ASIGNADOS» */
    static String mayusculasConGuiones(String nombre) {
        return nombre.replaceAll("(?<=[a-z0-9])(?=[A-Z])", "_").toUpperCase();
    }
}
