package ejemplo.talleres.espera;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** Estado del concepto ListaDeEspera: quién espera, en qué recurso y en qué puesto. */
@Entity
@Table(schema = "espera", name = "inscripcion")
class Inscripcion {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private long orden;

    private UUID recurso;

    private UUID solicitante;

    protected Inscripcion() {
    }

    Inscripcion(UUID recurso, UUID solicitante, long orden) {
        this.recurso = recurso;
        this.solicitante = solicitante;
        this.orden = orden;
    }

    ResultadoExtraccion.Extraido extraido() {
        return new ResultadoExtraccion.Extraido(solicitante, orden);
    }
}
