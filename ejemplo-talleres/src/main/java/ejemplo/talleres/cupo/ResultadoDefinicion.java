package ejemplo.talleres.cupo;

/** Resultado de definir (ADR 0004). */
public sealed interface ResultadoDefinicion {

    record Definida(int capacidad) implements ResultadoDefinicion {}

    /** Rechazo {@code POR_DEBAJO_DE_ASIGNADOS}: la capacidad pedida es menor que la cantidad ya asignada. */
    record PorDebajoDeAsignados() implements ResultadoDefinicion {}
}
