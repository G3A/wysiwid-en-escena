package ejemplo.talleres.cupo;

/** Invariante en el constructor compacto del registro. */
public record Capacidad(int valor) {

    public Capacidad {
        if (valor < 0) {
            throw new IllegalArgumentException("capacidad negativa: " + valor);
        }
    }
}
