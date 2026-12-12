package ejemplo.talleres.web;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

/** Estado del concepto Web: cada solicitud recibida y, si ya la tiene, su respuesta. */
@Entity
@Table(schema = "web", name = "solicitud")
class Solicitud {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    private String entrada;

    private Integer estado;

    private String respuesta;

    @Column(name = "recibida_en")
    private Instant recibidaEn;

    @Column(name = "respondida_en")
    private Instant respondidaEn;

    protected Solicitud() {
    }

    Solicitud(String entrada) {
        this.entrada = entrada;
        this.recibidaEn = Instant.now();
    }

    UUID id() { return id; }

    boolean respondida() { return estado != null; }

    void responder(int estado, String respuesta) {
        this.estado = estado;
        this.respuesta = respuesta;
        this.respondidaEn = Instant.now();
    }

    Integer estado() { return estado; }

    String respuesta() { return respuesta; }
}
