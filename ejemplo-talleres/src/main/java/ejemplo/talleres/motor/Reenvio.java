package ejemplo.talleres.motor;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Reenvía las evaluaciones que fallaron (ADR 0005). Spring Modulith deja una publicación en {@code FAILED} cuando la
 * evaluación lanza una excepción, y su monitor de publicaciones atascadas marca así también las que quedaron sin
 * procesar por una caída; pero no las reenvía solo. Esta tarea lo hace cada cierto intervalo, y abandona las que ya
 * fallaron demasiadas veces ({@code spring.modulith.events.resubmission.abandon-after-attempts}).
 * Reevaluar es seguro: cada disparo se ejecuta una sola vez por clave (ADR 0006).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
class Reenvio {

    private final FailedEventPublications fallidas;
    private final Duration edadMinima;

    Reenvio(FailedEventPublications fallidas,
            @Value("${talleres.motor.reenvio.edad-minima:PT30S}") Duration edadMinima) {
        this.fallidas = fallidas;
        this.edadMinima = edadMinima;
    }

    @Scheduled(fixedDelayString = "${talleres.motor.reenvio.intervalo:PT30S}",
               initialDelayString = "${talleres.motor.reenvio.intervalo:PT30S}")
    void reenviarFallidas() {
        fallidas.applyAbandonPolicy();
        fallidas.resubmit(ResubmissionOptions.defaults().withMinAge(edadMinima));
    }
}
