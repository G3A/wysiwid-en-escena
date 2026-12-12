package ejemplo.talleres.web;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * El concepto Web: toda solicitud externa entra como la acción {@code recibir} y sale con {@code responder}
 * (ADR 0007). No sabe de HTTP: el adaptador del módulo {@code http} traduce. No sabe qué se pide: lo deciden las reglas.
 */
@Service
@Transactional
public class Solicitudes {

    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() {};

    private final EntityManager em;
    private final JsonMapper json;

    Solicitudes(EntityManager em, JsonMapper json) {
        this.em = em;
        this.json = json;
    }

    /** recibir(entrada): registra el pedido tal como llegó (método, ruta, solicitante y datos). */
    public Recibida recibir(Map<String, Object> entrada) {
        Solicitud s = new Solicitud(json.writeValueAsString(entrada));
        em.persist(s);
        return new Recibida(s.id());
    }

    /** responder(solicitud, estado, cuerpo): una sola vez por solicitud. */
    public ResultadoRespuesta responder(UUID solicitud, int estado, Map<String, Object> cuerpo) {
        Solicitud s = em.find(Solicitud.class, solicitud);
        if (s == null) {
            return new ResultadoRespuesta.Desconocida();
        }
        if (s.respondida()) {
            return new ResultadoRespuesta.YaRespondida();
        }
        s.responder(estado, json.writeValueAsString(cuerpo == null ? Map.of() : cuerpo));
        return new ResultadoRespuesta.Respondida();
    }

    @Transactional(readOnly = true)
    public Optional<Respuesta> respuesta(UUID solicitud) {
        return Optional.ofNullable(em.find(Solicitud.class, solicitud))
                .filter(Solicitud::respondida)
                .map(s -> new Respuesta(s.estado(), json.readValue(s.respuesta(), MAPA)));
    }
}
