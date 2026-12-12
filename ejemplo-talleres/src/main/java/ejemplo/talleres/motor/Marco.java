package ejemplo.talleres.motor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Los valores ligados a las variables de una regla en un momento de su evaluación. */
public final class Marco {

    private final Map<String, Object> valores;

    Marco(Map<String, Object> valores) {
        this.valores = valores;
    }

    public Object valor(String variable) {
        if (!valores.containsKey(variable)) {
            throw new IllegalArgumentException("Variable sin ligar: " + variable);
        }
        return valores.get(variable);
    }

    public String texto(String variable) {
        return String.valueOf(valor(variable));
    }

    public Instant instante(String variable) {
        return Instant.parse(texto(variable));
    }

    public UUID uuid(String variable) {
        return UUID.fromString(texto(variable));
    }
}
