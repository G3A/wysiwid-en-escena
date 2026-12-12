package ejemplo.talleres.motor;

import java.util.LinkedHashMap;
import java.util.Map;

/** Paso del «entonces»: la acción que la regla pide, con sus argumentos (valores o variables). */
public final class Invocacion {

    final String concepto;
    final String accion;
    final Map<String, Object> argumentos = new LinkedHashMap<>();

    Invocacion(String concepto, String accion) {
        this.concepto = concepto;
        this.accion = accion;
    }

    public Invocacion con(String parametro, Object valorOVariable) {
        argumentos.put(parametro, valorOVariable);
        return this;
    }

    @Override
    public String toString() {
        return concepto + "." + accion;
    }
}
