package ejemplo.talleres.recordatorio;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** El concepto Recordatorio: acciones, consultas y acceso a su estado, en una sola clase (ADR 0012). */
@Service
@Transactional
public class Recordatorios {

    private final EntityManager em;

    Recordatorios(EntityManager em) {
        this.em = em;
    }

    /** programar(d, x, t): idempotente; reprogramar mueve la fecha. */
    public void programar(UUID destinatario, UUID asunto, Instant cuando) {
        em.createQuery("""
                        select r from Recordatorio r where r.destinatario = :destinatario and r.asunto = :asunto""",
                        Recordatorio.class)
                .setParameter("destinatario", destinatario)
                .setParameter("asunto", asunto)
                .getResultStream().findFirst()
                .ifPresentOrElse(r -> r.reprogramar(cuando),
                        () -> em.persist(new Recordatorio(destinatario, asunto, cuando)));
    }

    public void cancelar(UUID destinatario, UUID asunto) {
        em.createQuery("delete from Recordatorio r where r.destinatario = :destinatario and r.asunto = :asunto")
                .setParameter("destinatario", destinatario)
                .setParameter("asunto", asunto)
                .executeUpdate();
    }

    @Transactional(readOnly = true)
    public List<Pendiente> pendientesDe(UUID destinatario) {
        return em.createQuery("""
                        select new ejemplo.talleres.recordatorio.Pendiente(r.destinatario, r.asunto, r.cuando)
                          from Recordatorio r where r.destinatario = :destinatario order by r.cuando""", Pendiente.class)
                .setParameter("destinatario", destinatario)
                .getResultList();
    }

    @Transactional(readOnly = true)
    public List<Pendiente> vencidos(Instant ahora) {
        return em.createQuery("""
                        select new ejemplo.talleres.recordatorio.Pendiente(r.destinatario, r.asunto, r.cuando)
                          from Recordatorio r where r.cuando <= :ahora""", Pendiente.class)
                .setParameter("ahora", ahora)
                .getResultList();
    }
}
