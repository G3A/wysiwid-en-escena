package ejemplo.talleres.recordatorio;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** Estado del concepto Recordatorio. */
@Entity
@Table(schema = "recordatorio", name = "recordatorio")
class Recordatorio {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private UUID destinatario;

    private UUID asunto;

    private Instant cuando;

    protected Recordatorio() {
    }

    Recordatorio(UUID destinatario, UUID asunto, Instant cuando) {
        this.destinatario = destinatario;
        this.asunto = asunto;
        this.cuando = cuando;
    }

    void reprogramar(Instant nuevo) {
        this.cuando = nuevo;
    }
}
