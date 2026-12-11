package ejemplo.talleres.motor;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/**
 * Una acción pedida y su desenlace: qué concepto, qué acción, con qué entrada, en qué flujo, pedida por qué regla, y si
 * se completó (con su salida) o falló (con su falla).
 */
@Entity
@Table(schema = "motor", name = "ocurrencia")
class Ocurrencia {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private UUID flujo;

    private String concepto;

    private String accion;

    private String entrada;

    private String salida;

    /** Nula si la acción vino de afuera (raíz del flujo). */
    private String regla;

    /** Clave del disparo que la pidió (ADR 0006). */
    private String disparo;

    /** {@code completada} o {@code fallida}. */
    private String estado;

    /** Clase y mensaje de la excepción, si falló. */
    private String falla;

    @Column(name = "registrada_en")
    private Instant registradaEn;

    protected Ocurrencia() {
    }

    Ocurrencia(UUID flujo, String concepto, String accion, String entrada, String salida, String regla,
               String disparo) {
        this.flujo = flujo;
        this.concepto = concepto;
        this.accion = accion;
        this.entrada = entrada;
        this.salida = salida;
        this.regla = regla;
        this.disparo = disparo;
        this.estado = salida == null ? "fallida" : "completada";
        this.registradaEn = Instant.now();
    }

    static Ocurrencia fallida(UUID flujo, String concepto, String accion, String entrada, String regla, String disparo,
                              Throwable causa) {
        Ocurrencia o = new Ocurrencia(flujo, concepto, accion, entrada, null, regla, disparo);
        o.falla = causa.getClass().getSimpleName() + ": " + causa.getMessage();
        return o;
    }

    UUID id() { return id; }

    UUID flujo() { return flujo; }

    String concepto() { return concepto; }

    String accion() { return accion; }

    String entrada() { return entrada; }

    String salida() { return salida; }

    String regla() { return regla; }

    Instant registradaEn() { return registradaEn; }

    String estado() { return estado; }

    String falla() { return falla; }
}
