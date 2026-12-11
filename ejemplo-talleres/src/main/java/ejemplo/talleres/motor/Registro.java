package ejemplo.talleres.motor;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Una ocurrencia del registro, para leer la cadena causal de un flujo (ADR 0007). {@code estado} es {@code completada}
 * (con salida) o {@code fallida} (con falla y sin salida). Es de solo lectura: quien la recibe no puede alterar lo que
 * quedó registrado (control 8.28).
 */
public record Registro(UUID id, String concepto, String accion, Map<String, Object> entrada,
                       Map<String, Object> salida, String regla, String estado, String falla, Instant registrada) {

    /** Copias que admiten valores nulos (un JSON puede traerlos), a diferencia de {@code Map.copyOf}. */
    public Registro {
        entrada = Collections.unmodifiableMap(new LinkedHashMap<>(entrada));
        salida = salida == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(salida));
    }
}
