package ejemplo.talleres.cupo;

/** Resultado de liberar (ADR 0004). */
public sealed interface ResultadoLiberacion {

    record Liberado() implements ResultadoLiberacion {}

    /** Rechazo {@code NO_ASIGNADO}: el solicitante no tenía lugar; no cambia nada. */
    record NoAsignado() implements ResultadoLiberacion {}
}
