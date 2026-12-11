package ejemplo.talleres.cupo;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** Estado del concepto Cupo: quién tiene lugar en qué recurso. El solicitante es un id opaco (ADR 0002). */
@Entity
@Table(schema = "cupo", name = "asignacion")
class Asignacion {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private UUID recurso;

    private UUID solicitante;

    protected Asignacion() {
    }

    Asignacion(UUID recurso, UUID solicitante) {
        this.recurso = recurso;
        this.solicitante = solicitante;
    }
}
