package ejemplo.talleres.http;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import ejemplo.talleres.motor.Motor;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Todo pedido entra como {@code Web.recibir}; la respuesta es la que dé {@code Web.responder} en su flujo. Un POST lleva
 * sus datos en el cuerpo JSON; un GET, en los parámetros de la URL. Las reglas deciden qué se hace con cada uno.
 *
 * <p>ADR 0015: el solicitante lo pone este adaptador a partir del token verificado ({@link Identidad}); si el cliente
 * intenta declararlo, o declarar el método o la ruta, el pedido se rechaza. Sin regla que pueda arrancar con el pedido,
 * la respuesta es 404, o 401 si la habría con una identidad.
 */
@RestController
class AdaptadorHttp {

    static final String CABECERA_FLUJO = "X-Flujo";
    static final Duration ESPERA = Duration.ofSeconds(10);
    /** Campos que pone el adaptador; el cliente no puede mandarlos. */
    static final Set<String> RESERVADOS = Set.of("metodo", "ruta", "solicitante");

    private final Motor motor;
    private final Identidad identidad;

    AdaptadorHttp(Motor motor, Identidad identidad) {
        this.motor = motor;
        this.identidad = identidad;
    }

    @PostMapping("/**")
    ResponseEntity<Object> escribir(HttpServletRequest pedido,
                                    @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String autorizacion,
                                    @RequestBody(required = false) Map<String, Object> datos)
            throws InterruptedException {
        return atender(pedido, autorizacion, datos == null ? Map.of() : datos);
    }

    @GetMapping("/**")
    ResponseEntity<Object> leer(HttpServletRequest pedido,
                                @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String autorizacion,
                                @RequestParam Map<String, String> parametros)
            throws InterruptedException {
        return atender(pedido, autorizacion, Map.copyOf(parametros));
    }

    private ResponseEntity<Object> atender(HttpServletRequest pedido, String autorizacion, Map<String, ?> datos)
            throws InterruptedException {
        if (datos.keySet().stream().anyMatch(RESERVADOS::contains)) {
            return ResponseEntity.badRequest().body(Map.of("error", "campo reservado", "reservados", RESERVADOS));
        }
        Map<String, Object> entrada = new LinkedHashMap<>(datos);
        entrada.put("metodo", pedido.getMethod());
        entrada.put("ruta", pedido.getRequestURI());
        switch (identidad.de(autorizacion)) {
            case Identidad.Resultado.Invalida() -> {
                return noAutenticado();
            }
            case Identidad.Resultado.Titular(UUID sujeto) -> entrada.put("solicitante", sujeto.toString());
            case Identidad.Resultado.Anonimo() -> { }
        }
        if (!motor.hayReglaPara("Web", "recibir", entrada)) {
            if (!entrada.containsKey("solicitante")) {
                Map<String, Object> conIdentidad = new LinkedHashMap<>(entrada);
                conIdentidad.put("solicitante", UUID.randomUUID().toString());
                if (motor.hayReglaPara("Web", "recibir", conIdentidad)) {
                    return noAutenticado();
                }
            }
            return ResponseEntity.notFound().build();
        }
        UUID flujo = UUID.randomUUID();
        var respuesta = motor.esperar(flujo, "Web", "responder");
        motor.ejecutar(flujo, "Web", "recibir", entrada);
        try {
            Map<String, Object> r = respuesta.get(ESPERA.toMillis(), TimeUnit.MILLISECONDS);
            Object cuerpo = r.get("cuerpo");
            return ResponseEntity.status(((Number) r.get("estado")).intValue())
                    .header(CABECERA_FLUJO, flujo.toString())
                    .body(cuerpo instanceof Map<?, ?> m && m.isEmpty() ? null : cuerpo);
        } catch (TimeoutException e) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).header(CABECERA_FLUJO, flujo.toString()).build();
        } catch (ExecutionException e) {
            return ResponseEntity.internalServerError().header(CABECERA_FLUJO, flujo.toString()).build();
        }
    }

    private static ResponseEntity<Object> noAutenticado() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer").build();
    }
}
