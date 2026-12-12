package ejemplo.talleres.catalogo;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** El concepto Catalogo: acciones, consultas y acceso a su estado, en una sola clase (ADR 0012). */
@Service
@Transactional
public class Talleres {

    private final EntityManager em;

    Talleres(EntityManager em) {
        this.em = em;
    }

    public Publicado publicar(String titulo, Instant inicio, int capacidad) {
        Taller taller = new Taller(titulo, inicio, capacidad);
        em.persist(taller);
        return new Publicado(taller.id());
    }

    @Transactional(readOnly = true)
    public Optional<Instant> inicio(UUID oferta) {
        return Optional.ofNullable(em.find(Taller.class, oferta)).map(Taller::inicio);
    }
}
