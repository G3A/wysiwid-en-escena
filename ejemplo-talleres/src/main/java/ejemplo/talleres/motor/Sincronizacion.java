package ejemplo.talleres.motor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Una regla declarativa: «cuando» ocurren estas acciones en un mismo flujo, «donde» estas consultas dan estos valores,
 * «entonces» pedir estas acciones (ADR 0005). Es un dato, no código: el motor la valida al arrancar y la ejecuta.
 */
public final class Sincronizacion {

    /** Un cálculo del «donde»: agrega una variable a partir de las ya ligadas. */
    record Calculo(String variable, Function<Marco, Object> funcion) {}

    /** El «donde» sigue solo si la consulta no devuelve ninguna fila (la negación de una consulta). */
    record Ausencia(PatronDeConsulta consulta) {}

    /**
     * Reúne todos los marcos en uno solo: {@code variable} es la lista de la forma resuelta en cada marco, en orden. Así
     * una consulta de muchas filas produce una sola respuesta. Sin filas, la lista está vacía.
     */
    record Reunion(String variable, Object forma) {}

    final String nombre;
    final List<PatronDeAccion> cuando = new ArrayList<>();
    final List<Object> donde = new ArrayList<>();
    final List<Invocacion> entonces = new ArrayList<>();

    private Sincronizacion(String nombre) {
        this.nombre = nombre;
    }

    public static Constructor llamada(String nombre) {
        return new Constructor(new Sincronizacion(nombre));
    }

    public String nombre() {
        return nombre;
    }

    public static final class Constructor {

        private final Sincronizacion regla;

        private Constructor(Sincronizacion regla) {
            this.regla = regla;
        }

        public Constructor cuando(PatronDeAccion... acciones) {
            regla.cuando.addAll(List.of(acciones));
            return this;
        }

        public Constructor donde(PatronDeConsulta consulta) {
            regla.donde.add(consulta);
            return this;
        }

        public Constructor calcular(String variable, Function<Marco, Object> funcion) {
            regla.donde.add(new Calculo(variable, funcion));
            return this;
        }

        /** Sigue solo si {@code consulta} no devuelve filas. */
        public Constructor sinFilas(PatronDeConsulta consulta) {
            regla.donde.add(new Ausencia(consulta));
            return this;
        }

        /** Reúne los marcos en uno solo, con {@code variable} = la lista de {@code forma} resuelta en cada marco. */
        public Constructor reunir(String variable, Object forma) {
            regla.donde.add(new Reunion(variable, forma));
            return this;
        }

        public Sincronizacion entonces(Invocacion... acciones) {
            regla.entonces.addAll(List.of(acciones));
            return regla;
        }
    }
}
