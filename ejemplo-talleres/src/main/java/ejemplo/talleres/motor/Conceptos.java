package ejemplo.talleres.motor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Los conceptos que la composición entrega al motor, cada uno con su nombre. Las acciones son sus métodos públicos;
 * las consultas, los que son {@code @Transactional(readOnly = true)} (ADR 0003).
 */
public final class Conceptos {

    final Map<String, Object> porNombre = new LinkedHashMap<>();

    public Conceptos concepto(String nombre, Object implementacion) {
        if (porNombre.putIfAbsent(nombre, implementacion) != null) {
            throw new IllegalArgumentException("Concepto registrado dos veces: " + nombre);
        }
        return this;
    }
}
