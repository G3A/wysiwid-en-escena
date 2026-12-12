package ejemplo.talleres.motor;

/** Vocabulario para escribir reglas. Se usa con import static. */
public final class Dsl {

    private Dsl() {
    }

    public static Variable v(String nombre) {
        return new Variable(nombre);
    }

    /** Patrón del «cuando»: una acción ocurrida. */
    public static PatronDeAccion accion(String concepto, String accion) {
        return new PatronDeAccion(concepto, accion);
    }

    /** Paso del «donde»: una consulta. */
    public static PatronDeConsulta consulta(String concepto, String consulta) {
        return new PatronDeConsulta(concepto, consulta);
    }

    /** Paso del «entonces»: una acción a pedir. */
    public static Invocacion invocar(String concepto, String accion) {
        return new Invocacion(concepto, accion);
    }
}
