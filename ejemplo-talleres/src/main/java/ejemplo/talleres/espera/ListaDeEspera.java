package ejemplo.talleres.espera;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** El concepto ListaDeEspera: acciones, consultas y acceso a su estado, en una sola clase (ADR 0012). */
@Service
@Transactional
public class ListaDeEspera {

    /** Valor de tiempo de espera de bloqueo que Hibernate traduce a SKIP LOCKED. */
    private static final int SALTAR_BLOQUEADAS = -2;

    private final EntityManager em;

    ListaDeEspera(EntityManager em) {
        this.em = em;
    }

    /** anotar(r, s): idempotente; quien ya está conserva su lugar. */
    public void anotar(UUID recurso, UUID solicitante) {
        if (!esta(recurso, solicitante)) {
            em.persist(new Inscripcion(recurso, solicitante, siguienteOrden()));
        }
    }

    public void retirar(UUID recurso, UUID solicitante) {
        em.createQuery("delete from Inscripcion i where i.recurso = :recurso and i.solicitante = :solicitante")
                .setParameter("recurso", recurso)
                .setParameter("solicitante", solicitante)
                .executeUpdate();
    }

    /** extraerPrimero(r): quita y devuelve al primero en orden de llegada, con su puesto (ADR 0009). */
    public ResultadoExtraccion extraerPrimero(UUID recurso) {
        List<Inscripcion> primero = em.createQuery("""
                        select i from Inscripcion i where i.recurso = :recurso order by i.orden""", Inscripcion.class)
                .setParameter("recurso", recurso)
                .setMaxResults(1)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .setHint("jakarta.persistence.lock.timeout", SALTAR_BLOQUEADAS)
                .getResultList();
        primero.forEach(em::remove);
        return primero.stream().findFirst()
                .<ResultadoExtraccion>map(Inscripcion::extraido)
                .orElseGet(ResultadoExtraccion.FilaVacia::new);
    }

    /** restituir(r, s, orden): inversa de extraerPrimero; devuelve al solicitante a su puesto. Idempotente. */
    public void restituir(UUID recurso, UUID solicitante, long orden) {
        if (!esta(recurso, solicitante)) {
            em.persist(new Inscripcion(recurso, solicitante, orden));
        }
    }

    @Transactional(readOnly = true)
    public List<UUID> enEspera(UUID recurso) {
        return em.createQuery("""
                        select i.solicitante from Inscripcion i where i.recurso = :recurso order by i.orden""", UUID.class)
                .setParameter("recurso", recurso)
                .getResultList();
    }

    private boolean esta(UUID recurso, UUID solicitante) {
        return em.createQuery("""
                        select count(i) from Inscripcion i where i.recurso = :recurso and i.solicitante = :solicitante""",
                        Long.class)
                .setParameter("recurso", recurso)
                .setParameter("solicitante", solicitante)
                .getSingleResult() > 0;
    }

    /** JPA no genera valores fuera del id: el orden de llegada sale de la secuencia de la columna identidad. */
    private long siguienteOrden() {
        return ((Number) em.createNativeQuery(
                        "select nextval(pg_get_serial_sequence('espera.inscripcion', 'orden'))")
                .getSingleResult()).longValue();
    }
}
