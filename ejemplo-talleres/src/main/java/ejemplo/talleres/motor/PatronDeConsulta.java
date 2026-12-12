package ejemplo.talleres.motor;

import java.util.LinkedHashMap;
import java.util.Map;

/** Paso del «donde»: una consulta a un concepto. Cada fila de la respuesta produce un marco. */
public final class PatronDeConsulta {

    final String concepto;
    final String consulta;
    final Map<String, Object> entrada = new LinkedHashMap<>();
    final Map<String, Object> salida = new LinkedHashMap<>();

    PatronDeConsulta(String concepto, String consulta) {
        this.concepto = concepto;
        this.consulta = consulta;
    }

    public PatronDeConsulta entrada(String campo, Object valorOVariable) {
        entrada.put(campo, valorOVariable);
        return this;
    }

    public PatronDeConsulta salida(String campo, Object valorOVariable) {
        salida.put(campo, valorOVariable);
        return this;
    }

    @Override
    public String toString() {
        return concepto + "." + consulta;
    }
}
