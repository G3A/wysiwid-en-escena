package ejemplo.talleres.espera;

import java.util.UUID;

/** Resultado de extraerPrimero. */
public sealed interface ResultadoExtraccion {

    /** Salió el primero de la fila; {@code orden} es su puesto, lo necesario para restituirlo. */
    record Extraido(UUID solicitante, long orden) implements ResultadoExtraccion {}

    /** No había nadie esperando. */
    record FilaVacia() implements ResultadoExtraccion {}
}
