package ejemplo.talleres.cupo;

/**
 * Resultado de tomar (ADR 0004): un solo caso de éxito, con los mismos campos en todas sus ramas, y un caso por cada
 * rechazo de la especificación, sin datos ({@code AGOTADO}, {@code NO_EXISTE}).
 */
public sealed interface ResultadoToma {

    /** Tiene lugar; {@code nueva} es falso si ya lo tenía (tomar es idempotente). */
    record Tomado(int ocupados, boolean nueva) implements ResultadoToma {}

    /** Rechazo {@code AGOTADO}: no quedan lugares. */
    record Agotado() implements ResultadoToma {}

    /** Rechazo {@code NO_EXISTE}: el recurso no tiene capacidad definida. */
    record NoExiste() implements ResultadoToma {}
}
