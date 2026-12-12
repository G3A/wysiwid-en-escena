package ejemplo.talleres.permiso;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El concepto Permiso: acciones, consultas y acceso a su estado, en una sola clase (ADR 0012). No sabe quién es nadie
 * ni qué significa cada permiso: guarda qué titular tiene qué permiso. Las reglas lo consultan antes de actuar
 * (ADR 0015).
 */
@Service
@Transactional
public class Permisos {

    private final EntityManager em;

    Permisos(EntityManager em) {
        this.em = em;
    }

    /** otorgar(t, p): idempotente; otorgar dos veces deja un solo permiso. */
    public void otorgar(UUID titular, String permiso) {
        // SQL nativo: JPA no tiene «insertar si no existe»; ON CONFLICT lo resuelve sin excepción ni carrera.
        em.createNativeQuery("""
                        INSERT INTO permiso.otorgamiento (titular, permiso) VALUES (:titular, :permiso)
                        ON CONFLICT (titular, permiso) DO NOTHING""")
                .setParameter("titular", titular)
                .setParameter("permiso", permiso)
                .executeUpdate();
    }

    /** revocar(t, p): idempotente; revocar lo que no se tiene no cambia nada. */
    public void revocar(UUID titular, String permiso) {
        em.createQuery("delete from Otorgamiento o where o.titular = :titular and o.permiso = :permiso")
                .setParameter("titular", titular)
                .setParameter("permiso", permiso)
                .executeUpdate();
    }

    @Transactional(readOnly = true)
    public Optional<Otorgado> otorgado(UUID titular, String permiso) {
        return em.createQuery("""
                        select new ejemplo.talleres.permiso.Otorgado(o.titular, o.permiso)
                          from Otorgamiento o where o.titular = :titular and o.permiso = :permiso""", Otorgado.class)
                .setParameter("titular", titular)
                .setParameter("permiso", permiso)
                .getResultStream().findFirst();
    }
}
