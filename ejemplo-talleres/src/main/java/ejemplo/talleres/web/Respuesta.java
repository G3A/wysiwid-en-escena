package ejemplo.talleres.web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** La respuesta dada a una solicitud. Es de solo lectura (control 8.28). */
public record Respuesta(int estado, Map<String, Object> cuerpo) {

    public Respuesta {
        cuerpo = Collections.unmodifiableMap(new LinkedHashMap<>(cuerpo));
    }
}
