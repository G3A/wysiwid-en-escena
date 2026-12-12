package ejemplo.talleres.catalogo;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** Estado del concepto Catalogo: cada oferta publicada (aquí, un taller). */
@Entity
@Table(schema = "catalogo", name = "taller")
class Taller {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private String titulo;

    private Instant inicio;

    private int capacidad;

    protected Taller() {
    }

    Taller(String titulo, Instant inicio, int capacidad) {
        this.titulo = titulo;
        this.inicio = inicio;
        this.capacidad = capacidad;
    }

    UUID id() { return id; }

    Instant inicio() { return inicio; }
}
