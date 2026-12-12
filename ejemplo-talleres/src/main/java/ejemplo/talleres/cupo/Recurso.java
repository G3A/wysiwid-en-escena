package ejemplo.talleres.cupo;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

/** Estado del concepto Cupo: la capacidad de cada recurso. Invisible fuera del paquete (ADR 0012). */
@Entity
@Table(schema = "cupo", name = "recurso")
class Recurso {

    @Id
    private UUID id;

    private int capacidad;

    private int ocupados;

    /** Columna generada virtual de PostgreSQL 18: la calcula la base; Hibernate la relee tras escribir. */
    @Generated(event = { EventType.INSERT, EventType.UPDATE })
    private Integer disponibles;

    protected Recurso() {
    }

    Recurso(UUID id, int capacidad) {
        this.id = id;
        this.capacidad = capacidad;
    }

    int capacidad() { return capacidad; }

    int ocupados() { return ocupados; }

    int disponibles() { return disponibles; }

    boolean lleno() { return ocupados >= capacidad; }

    void cambiarCapacidad(int nueva) { this.capacidad = nueva; }

    void ocupar() { this.ocupados++; }

    void desocupar() { this.ocupados--; }
}
