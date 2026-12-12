package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.sincronizaciones.Pedidos.consultar;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.espera.ListaDeEspera;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import ejemplo.talleres.recordatorio.Recordatorios;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * ADR 0007. Las lecturas también son pedidos al concepto Web: una regla consulta los conceptos en su «donde», reúne las
 * filas en una sola respuesta, y responde. Una consulta sin filas lleva a otra regla (404).
 */
@SpringBootTest
@Import(PostgresDePrueba.class)
class LecturasTest {

    @Autowired Motor motor;
    @Autowired Cupos cupos;
    @Autowired ListaDeEspera espera;
    @Autowired Recordatorios recordatorios;

    @Test
    void consultarDisponibles() throws Exception {
        var t = UUID.randomUUID();
        cupos.definir(t, 3);
        cupos.tomar(t, UUID.randomUUID());

        var r = consultar(motor, "/disponibles", null, Map.of("taller", t.toString()));

        assertThat(r.estado()).isEqualTo(200);
        assertThat(r.cuerpo()).containsEntry("taller", t.toString()).containsEntry("disponibles", 2);
    }

    @Test
    void consultarDisponiblesDeUnTallerSinCupoRespondeNoEncontrado() throws Exception {
        var r = consultar(motor, "/disponibles", null, Map.of("taller", UUID.randomUUID().toString()));

        assertThat(r.estado()).isEqualTo(404);
    }

    @Test
    void consultarLaEsperaReuneTodasLasFilasEnUnaSolaRespuesta() throws Exception {
        var t = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        espera.anotar(t, a);
        espera.anotar(t, b);

        var r = consultar(motor, "/espera", null, Map.of("taller", t.toString()));

        assertThat(r.estado()).isEqualTo(200);
        assertThat(r.cuerpo().get("enEspera")).isEqualTo(List.of(a.toString(), b.toString()));
        assertThat(motor.registro(r.flujo())).filteredOn(x -> x.accion().equals("responder")).hasSize(1);
    }

    @Test
    void consultarUnaEsperaVaciaDevuelveUnaListaVacia() throws Exception {
        var r = consultar(motor, "/espera", null, Map.of("taller", UUID.randomUUID().toString()));

        assertThat(r.estado()).isEqualTo(200);
        assertThat(r.cuerpo().get("enEspera")).isEqualTo(List.of());
    }

    @Test
    void consultarMisRecordatorios_yLaLecturaQuedaRegistradaEnSuFlujo() throws Exception {
        var yo = UUID.randomUUID();
        var asunto = UUID.randomUUID();
        var cuando = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        recordatorios.programar(yo, asunto, cuando);

        var r = consultar(motor, "/recordatorios", yo, Map.of());

        assertThat(r.estado()).isEqualTo(200);
        assertThat(r.cuerpo().get("pendientes"))
                .isEqualTo(List.of(Map.of("asunto", asunto.toString(), "cuando", cuando.toString())));
        assertThat(motor.registro(r.flujo()))
                .extracting(Registro::concepto, Registro::accion, Registro::regla)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Web", "recibir", null),
                        org.assertj.core.groups.Tuple.tuple("Web", "responder", "ConsultarMisRecordatorios"));
    }

    static final Duration PLAZO = Duration.ofSeconds(10);
}
