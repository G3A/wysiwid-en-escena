package ejemplo.talleres.cupo;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El concepto Cupo: sus acciones, sus consultas y el acceso a su estado, en una sola clase (ADR 0012). No sabe que
 * existen otros conceptos ni el motor: cada acción devuelve un resultado sellado (ADR 0004), y el motor la registra.
 * La capacidad se decide bajo un bloqueo de fila del recurso (ADR 0009).
 */
@Service
@Transactional
public class Cupos {

    private final EntityManager em;

    Cupos(EntityManager em) {
        this.em = em;
    }

    /** definir(r, n): fija la capacidad; rechaza n menor que los asignados. */
    public ResultadoDefinicion definir(UUID recurso, int capacidad) {
        return definir(recurso, new Capacidad(capacidad));
    }

    private ResultadoDefinicion definir(UUID recurso, Capacidad capacidad) {
        Recurso r = em.find(Recurso.class, recurso, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {
            em.persist(new Recurso(recurso, capacidad.valor()));
            return new ResultadoDefinicion.Definida(capacidad.valor());
        }
        if (capacidad.valor() < r.ocupados()) {
            return new ResultadoDefinicion.PorDebajoDeAsignados();
        }
        r.cambiarCapacidad(capacidad.valor());
        return new ResultadoDefinicion.Definida(capacidad.valor());
    }

    /** tomar(r, s): bajo el bloqueo del recurso, las tomas del mismo recurso se ejecutan de a una. */
    public ResultadoToma tomar(UUID recurso, UUID solicitante) {
        Recurso r = em.find(Recurso.class, recurso, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {
            return new ResultadoToma.NoExiste();
        }
        if (asignado(recurso, solicitante)) {
            return new ResultadoToma.Tomado(r.ocupados(), false);
        }
        if (r.lleno()) {
            return new ResultadoToma.Agotado();
        }
        em.persist(new Asignacion(recurso, solicitante));
        r.ocupar();
        return new ResultadoToma.Tomado(r.ocupados(), true);
    }

    public ResultadoLiberacion liberar(UUID recurso, UUID solicitante) {
        Recurso r = em.find(Recurso.class, recurso, LockModeType.PESSIMISTIC_WRITE);
        if (r == null) {
            return new ResultadoLiberacion.NoAsignado();
        }
        int borradas = em.createQuery("""
                        delete from Asignacion a where a.recurso = :recurso and a.solicitante = :solicitante""")
                .setParameter("recurso", recurso)
                .setParameter("solicitante", solicitante)
                .executeUpdate();
        if (borradas == 0) {
            return new ResultadoLiberacion.NoAsignado();
        }
        r.desocupar();
        return new ResultadoLiberacion.Liberado();
    }

    /** Sin valor si el recurso no tiene capacidad definida. */
    @Transactional(readOnly = true)
    public Optional<Integer> disponibles(UUID recurso) {
        return Optional.ofNullable(em.find(Recurso.class, recurso)).map(Recurso::disponibles);
    }

    @Transactional(readOnly = true)
    public boolean asignado(UUID recurso, UUID solicitante) {
        return em.createQuery("""
                        select count(a) from Asignacion a where a.recurso = :recurso and a.solicitante = :solicitante""",
                        Long.class)
                .setParameter("recurso", recurso)
                .setParameter("solicitante", solicitante)
                .getSingleResult() > 0;
    }
}
