package ejemplo.talleres.sincronizaciones;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.espera.ListaDeEspera;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * La carrera por un lugar liberado (ADR 0008) y la reentrega de una ocurrencia (ADR 0006). La evaluación automática
 * está apagada: la prueba decide cuándo y cuántas veces el motor evalúa, para forzar cada escenario.
 */
@SpringBootTest(properties = "talleres.motor.evaluacion-automatica=false")
@Import(PostgresDePrueba.class)
class CompensacionEIdempotenciaTest {

    @Autowired Motor motor;
    @Autowired Cupos cupos;
    @Autowired ListaDeEspera espera;
    @Autowired JdbcClient jdbc;

    /** Carla toma el lugar que Ana liberó antes de que el motor evalúe: Beto no pierde su puesto. */
    @Test
    void carrera_elPrimeroEnEsperaConservaSuPuesto() {
        var r = UUID.randomUUID();
        var ana = UUID.randomUUID();
        var carla = UUID.randomUUID();
        var beto = UUID.randomUUID();
        var dani = UUID.randomUUID();
        cupos.definir(r, 1);
        cupos.tomar(r, ana);
        espera.anotar(r, beto);
        espera.anotar(r, dani);
        var flujo = UUID.randomUUID();

        motor.ejecutar(flujo, "Cupo", "liberar", Map.of("recurso", r, "solicitante", ana));
        cupos.tomar(r, carla);             // llega antes de que el motor evalúe
        motor.evaluarFlujo(flujo);

        assertThat(espera.enEspera(r)).containsExactly(beto, dani);
        assertThat(cupos.asignado(r, carla)).isTrue();
        assertThat(motor.registro(flujo)).extracting(Registro::regla).contains("RestituirSiNoSePromovio")
                .doesNotContain("EsperarSiAgotado");
    }

    /** La misma ocurrencia evaluada dos veces: una liberación promueve a una sola persona. */
    @Test
    void reentrega_unaLiberacionPromueveAUnaSolaPersona() {
        var escenario = dosLugaresLibresYDosEnEspera();

        motor.evaluar(escenario.liberacion());
        motor.evaluar(escenario.liberacion());   // reentrega
        motor.evaluarFlujo(escenario.flujo());

        assertThat(cupos.asignado(escenario.recurso(), escenario.beto())).isTrue();
        assertThat(espera.enEspera(escenario.recurso())).containsExactly(escenario.dani());
        assertThat(disparosDePromocion(escenario.flujo())).isEqualTo(1);
    }

    /** Dos evaluaciones simultáneas de la misma ocurrencia: la regla dispara exactamente una vez. */
    @Test
    void reentregaConcurrente_disparaExactamenteUnaVez() throws Exception {
        var escenario = dosLugaresLibresYDosEnEspera();

        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            var uno = hilos.submit(() -> motor.evaluar(escenario.liberacion()));
            var dos = hilos.submit(() -> motor.evaluar(escenario.liberacion()));
            uno.get();
            dos.get();
        }
        motor.evaluarFlujo(escenario.flujo());

        assertThat(espera.enEspera(escenario.recurso())).containsExactly(escenario.dani());
        assertThat(disparosDePromocion(escenario.flujo())).isEqualTo(1);
    }

    private record Escenario(UUID flujo, UUID liberacion, UUID recurso, UUID beto, UUID dani) {}

    /** Capacidad 3, dos lugares ocupados; uno se libera en un flujo: quedan 2 libres y 2 personas esperando. */
    private Escenario dosLugaresLibresYDosEnEspera() {
        var r = UUID.randomUUID();
        var x = UUID.randomUUID();
        var y = UUID.randomUUID();
        var beto = UUID.randomUUID();
        var dani = UUID.randomUUID();
        cupos.definir(r, 3);
        cupos.tomar(r, x);
        cupos.tomar(r, y);
        espera.anotar(r, beto);
        espera.anotar(r, dani);
        var flujo = UUID.randomUUID();
        motor.ejecutar(flujo, "Cupo", "liberar", Map.of("recurso", r, "solicitante", y));
        UUID liberacion = motor.registro(flujo).getFirst().id();
        return new Escenario(flujo, liberacion, r, beto, dani);
    }

    private int disparosDePromocion(UUID flujo) {
        return jdbc.sql("SELECT count(*) FROM motor.disparo WHERE regla = 'PromoverDesdeEspera' AND flujo = :f")
                .param("f", flujo).query(Integer.class).single();
    }
}
