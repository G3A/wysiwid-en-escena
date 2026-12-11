package ejemplo.talleres.sincronizaciones;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import ejemplo.talleres.motor.Motor;

/** Hace pedidos (escrituras y lecturas) como el adaptador HTTP: Web.recibir en un flujo nuevo, y espera su Web.responder. */
final class Pedidos {

    record Respuesta(UUID flujo, int estado, Map<String, Object> cuerpo) {}

    private Pedidos() {
    }

    static Respuesta pedir(Motor motor, String ruta, UUID solicitante, Map<String, Object> datos) throws Exception {
        return pedir(motor, "POST", ruta, solicitante, datos);
    }

    static Respuesta consultar(Motor motor, String ruta, UUID solicitante, Map<String, Object> parametros)
            throws Exception {
        return pedir(motor, "GET", ruta, solicitante, parametros);
    }

    @SuppressWarnings("unchecked")
    static Respuesta pedir(Motor motor, String metodo, String ruta, UUID solicitante, Map<String, Object> datos)
            throws Exception {
        Map<String, Object> entrada = new LinkedHashMap<>(datos);
        entrada.put("metodo", metodo);
        entrada.put("ruta", ruta);
        if (solicitante != null) {
            entrada.put("solicitante", solicitante.toString());
        }
        UUID flujo = UUID.randomUUID();
        var respuesta = motor.esperar(flujo, "Web", "responder");
        motor.ejecutar(flujo, "Web", "recibir", entrada);
        Map<String, Object> r = respuesta.get(Duration.ofSeconds(10).toMillis(), TimeUnit.MILLISECONDS);
        return new Respuesta(flujo, ((Number) r.get("estado")).intValue(), (Map<String, Object>) r.get("cuerpo"));
    }
}
