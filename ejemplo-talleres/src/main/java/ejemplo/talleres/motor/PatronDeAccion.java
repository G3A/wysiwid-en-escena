package ejemplo.talleres.motor;

import java.util.LinkedHashMap;
import java.util.Map;

/** Patrón del «cuando»: una acción ocurrida, con lo que recibió y lo que devolvió. */
public final class PatronDeAccion {

    final String concepto;
    final String accion;
    final Map<String, Object> entrada = new LinkedHashMap<>();
    final Map<String, Object> salida = new LinkedHashMap<>();

    PatronDeAccion(String concepto, String accion) {
        this.concepto = concepto;
        this.accion = accion;
    }

    public PatronDeAccion entrada(String campo, Object valorOVariable) {
        entrada.put(campo, valorOVariable);
        return this;
    }

    public PatronDeAccion salida(String campo, Object valorOVariable) {
        salida.put(campo, valorOVariable);
        return this;
    }

    boolean es(String concepto, String accion) {
        return this.concepto.equals(concepto) && this.accion.equals(accion);
    }

    @Override
    public String toString() {
        return concepto + "." + accion;
    }
}
