package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.motor.Dsl.accion;
import static ejemplo.talleres.motor.Dsl.invocar;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.motor.Conceptos;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import ejemplo.talleres.motor.Sincronizacion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * ADR 0005. Una regla que falla por una causa pasajera se vuelve a intentar sola: la publicación queda fallida en el
 * registro de Spring Modulith y el motor la reenvía. Se usa un concepto de prueba que falla la primera vez.
 */
@SpringBootTest(properties = {
        "talleres.motor.reenvio.intervalo=PT1S",
        "talleres.motor.reenvio.edad-minima=PT1S" })
@Import({ PostgresDePrueba.class, ReenvioTest.Sonda.class })
class ReenvioTest {

    @Autowired Motor motor;

    @Test
    void unaReglaQueFallaUnaVezTerminaCompletandosePorElReenvio() {
        var flujo = UUID.randomUUID();

        motor.ejecutar(flujo, "Sonda", "empezar", Map.of());

        await().atMost(Duration.ofSeconds(20)).until(() -> motor.registro(flujo).stream()
                .anyMatch(r -> r.accion().equals("fallarLaPrimeraVez") && r.estado().equals("completada")));
        assertThat(motor.registro(flujo))
                .filteredOn(r -> r.accion().equals("fallarLaPrimeraVez"))
                .extracting(Registro::estado, Registro::regla)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("fallida", "ReintentarSonda"),
                        org.assertj.core.groups.Tuple.tuple("completada", "ReintentarSonda"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Sonda {

        /** Concepto de prueba: su acción falla la primera vez que se la pide y funciona después. */
        public static class Inestable {
            private final AtomicInteger intentos = new AtomicInteger();

            public void empezar() {
            }

            public void fallarLaPrimeraVez() {
                if (intentos.incrementAndGet() == 1) {
                    throw new IllegalStateException("falla pasajera");
                }
            }
        }

        @Bean
        Inestable inestable() {
            return new Inestable();
        }

        @Bean
        Conceptos conceptosDePrueba(Inestable inestable) {
            return new Conceptos().concepto("Sonda", inestable);
        }

        @Bean
        Sincronizacion reintentarSonda() {
            return Sincronizacion.llamada("ReintentarSonda")
                    .cuando(accion("Sonda", "empezar"))
                    .entonces(invocar("Sonda", "fallarLaPrimeraVez"));
        }
    }
}
