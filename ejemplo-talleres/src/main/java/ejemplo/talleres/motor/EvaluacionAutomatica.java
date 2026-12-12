package ejemplo.talleres.motor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Evalúa las reglas después del commit de cada acción, de forma asíncrona (ADR 0005). Spring Modulith guarda el evento
 * en el registro de publicaciones en la misma transacción que la acción; si esta evaluación falla, la publicación queda
 * {@code FAILED} y la reenvía {@link Reenvio}.
 * No abre transacción propia: cada disparo abre la suya (ADR 0006).
 */
@Component
class EvaluacionAutomatica {

    private final Motor motor;
    private final boolean activa;

    EvaluacionAutomatica(Motor motor, @Value("${talleres.motor.evaluacion-automatica:true}") boolean activa) {
        this.motor = motor;
        this.activa = activa;
    }

    @Async
    @TransactionalEventListener
    void alRegistrarse(CompletacionRegistrada completacion) {
        if (!activa) {
            return;
        }
        try {
            motor.evaluar(completacion.ocurrencia());
        } catch (RuntimeException e) {
            motor.notificarFalla(completacion.flujo(), e);
            throw e;
        }
    }
}
