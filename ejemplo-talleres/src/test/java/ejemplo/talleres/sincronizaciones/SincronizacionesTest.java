package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.sincronizaciones.Pedidos.pedir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.espera.ListaDeEspera;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import ejemplo.talleres.recordatorio.Pendiente;
import ejemplo.talleres.recordatorio.Recordatorios;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Las reglas declarativas, ejecutadas por el motor sobre flujos reales que empiezan en Web.recibir (ADR 0005). */
@SpringBootTest
@Import(PostgresDePrueba.class)
class SincronizacionesTest {

    static final Duration PLAZO = Duration.ofSeconds(10);

    @Autowired Motor motor;

    @Autowired ejemplo.talleres.permiso.Permisos permisos;

    /** Una persona con permiso para publicar talleres (ADR 0015). */
    private UUID organizador() {
        var o = UUID.randomUUID();
        permisos.otorgar(o, "publicar-talleres");
        return o;
    }
    @Autowired Cupos cupos;
    @Autowired ListaDeEspera espera;
    @Autowired Recordatorios recordatorios;

    @Test
    void elMotorTieneLasVeintiseisReglasConNombresUnicos() {
        assertThat(motor.nombresDeReglas()).hasSize(26).doesNotHaveDuplicates();
    }

    @Test
    void publicarRespondeYDefineElCupo() throws Exception {
        var r = pedir(motor, "/talleres", organizador(), Map.of("titulo", "Java 25", "inicio", inicioEnUnaSemana().toString(),
                "capacidad", 3));

        assertThat(r.estado()).isEqualTo(201);
        UUID taller = UUID.fromString((String) r.cuerpo().get("taller"));
        await().atMost(PLAZO).until(() -> disponiblesSiExiste(taller) == 3);
    }

    @Test
    void sinLugarRespondeAgotadoYAnotaEnEspera() throws Exception {
        var t = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        cupos.definir(t, 1);
        cupos.tomar(t, a);

        var r = pedir(motor, "/inscripciones", b, Map.of("taller", t.toString()));

        assertThat(r.estado()).isEqualTo(409);
        assertThat(r.cuerpo()).containsEntry("error", "agotado");
        await().atMost(PLAZO).until(() -> espera.enEspera(t).contains(b));
    }

    @Test
    void cancelarPromueveAlPrimeroEnEspera_yLaCadenaCausalQuedaRegistrada() throws Exception {
        var t = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        cupos.definir(t, 1);
        cupos.tomar(t, a);
        espera.anotar(t, b);

        var r = pedir(motor, "/inscripciones/cancelar", a, Map.of("taller", t.toString()));

        assertThat(r.estado()).isEqualTo(204);
        await().atMost(PLAZO).until(() -> cupos.asignado(t, b));
        await().atMost(PLAZO).until(() -> motor.registro(r.flujo()).stream()
                .anyMatch(x -> x.accion().equals("tomar")));
        assertThat(motor.registro(r.flujo()))
                .extracting(Registro::concepto, Registro::accion, Registro::regla)
                .contains(
                        tuple("Web", "recibir", null),
                        tuple("Cupo", "liberar", "CancelarInscripcion"),
                        tuple("ListaDeEspera", "extraerPrimero", "PromoverDesdeEspera"),
                        tuple("Cupo", "tomar", "TomarAlPromovido"),
                        tuple("Web", "responder", "ResponderCancelado"));
    }

    /** El flujo completo: publicar, inscribirse, agotarse, cancelar, promover y mover los recordatorios. */
    @Test
    void elFlujoCompletoPorPedidos() throws Exception {
        var inicio = inicioEnUnaSemana();
        var ana = UUID.randomUUID();
        var beto = UUID.randomUUID();
        var publicado = pedir(motor, "/talleres", organizador(),
                Map.of("titulo", "Conceptos", "inicio", inicio.toString(), "capacidad", 1));
        String taller = (String) publicado.cuerpo().get("taller");
        await().atMost(PLAZO).until(() -> disponiblesSiExiste(UUID.fromString(taller)) == 1);

        assertThat(pedir(motor, "/inscripciones", ana, Map.of("taller", taller)).estado()).isEqualTo(201);
        await().atMost(PLAZO).until(() -> !recordatorios.pendientesDe(ana).isEmpty());
        assertThat(recordatorios.pendientesDe(ana)).extracting(Pendiente::cuando)
                .containsExactly(inicio.minus(Duration.ofHours(24)));

        assertThat(pedir(motor, "/inscripciones", beto, Map.of("taller", taller)).estado()).isEqualTo(409);
        await().atMost(PLAZO).until(() -> espera.enEspera(UUID.fromString(taller)).contains(beto));

        assertThat(pedir(motor, "/inscripciones/cancelar", ana, Map.of("taller", taller)).estado()).isEqualTo(204);
        await().atMost(PLAZO).until(() -> cupos.asignado(UUID.fromString(taller), beto));
        await().atMost(PLAZO).until(() -> !recordatorios.pendientesDe(beto).isEmpty());
        await().atMost(PLAZO).until(() -> recordatorios.pendientesDe(ana).isEmpty());
    }

    private Integer disponiblesSiExiste(UUID recurso) {
        return cupos.disponibles(recurso).orElse(-1);
    }

    private static Instant inicioEnUnaSemana() {
        return Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }
}
