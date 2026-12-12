package ejemplo.talleres.permiso;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Estado del concepto Permiso: cada permiso otorgado a un titular. Se inserta con SQL nativo (ver Permisos.otorgar). */
@Entity
@Table(schema = "permiso", name = "otorgamiento")
class Otorgamiento {

    @Id
    private UUID id;

    private UUID titular;

    private String permiso;

    protected Otorgamiento() {
    }

    UUID titular() { return titular; }

    String permiso() { return permiso; }
}
