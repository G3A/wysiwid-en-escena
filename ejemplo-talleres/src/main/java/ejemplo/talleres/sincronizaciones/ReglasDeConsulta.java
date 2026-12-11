package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.motor.Dsl.accion;
import static ejemplo.talleres.motor.Dsl.consulta;
import static ejemplo.talleres.motor.Dsl.invocar;
import static ejemplo.talleres.motor.Dsl.v;

import java.util.Map;

import ejemplo.talleres.motor.PatronDeAccion;
import ejemplo.talleres.motor.Sincronizacion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Lecturas (ADR 0007): un GET es un pedido más al concepto Web. El «donde» consulta los conceptos, {@code reunir} junta
 * las filas en una sola respuesta y {@code sinFilas} decide el caso en que no hay nada.
 */
@Configuration(proxyBeanMethods = false)
class ReglasDeConsulta {

    private static PatronDeAccion lectura(String ruta) {
        return accion("Web", "recibir").entrada("metodo", "GET").entrada("ruta", ruta).salida("solicitud", v("w"));
    }

    /** cuando GET /disponibles?taller=t donde Cupo.disponibles(t) → d entonces Web.responder(200, {taller, disponibles}) */
    @Bean
    Sincronizacion consultarDisponibles() {
        return Sincronizacion.llamada("ConsultarDisponibles")
                .cuando(lectura("/disponibles").entrada("taller", v("t")))
                .donde(consulta("Cupo", "disponibles").entrada("recurso", v("t")).salida("disponibles", v("d")))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 200)
                        .con("cuerpo", Map.of("taller", v("t"), "disponibles", v("d"))));
    }

    /** cuando GET /disponibles?taller=t y Cupo.disponibles(t) no tiene filas entonces Web.responder(404) */
    @Bean
    Sincronizacion consultarDisponiblesSinCupo() {
        return Sincronizacion.llamada("ConsultarDisponiblesSinCupo")
                .cuando(lectura("/disponibles").entrada("taller", v("t")))
                .sinFilas(consulta("Cupo", "disponibles").entrada("recurso", v("t")))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 404)
                        .con("cuerpo", Map.of("error", "taller sin cupo definido")));
    }

    /** cuando GET /espera?taller=t donde ListaDeEspera.enEspera(t) → s, reunir s entonces Web.responder(200, {enEspera}) */
    @Bean
    Sincronizacion consultarEspera() {
        return Sincronizacion.llamada("ConsultarEspera")
                .cuando(lectura("/espera").entrada("taller", v("t")))
                .donde(consulta("ListaDeEspera", "enEspera").entrada("recurso", v("t")).salida("enEspera", v("s")))
                .reunir("fila", v("s"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 200)
                        .con("cuerpo", Map.of("taller", v("t"), "enEspera", v("fila"))));
    }

    /** cuando GET /recordatorios (solicitante s, del token) donde Recordatorio.pendientesDe(s), reunidos entonces Web.responder(200) */
    @Bean
    Sincronizacion consultarMisRecordatorios() {
        return Sincronizacion.llamada("ConsultarMisRecordatorios")
                .cuando(lectura("/recordatorios").entrada("solicitante", v("s")))
                .donde(consulta("Recordatorio", "pendientesDe").entrada("destinatario", v("s"))
                        .salida("asunto", v("a")).salida("cuando", v("c")))
                .reunir("pendientes", Map.of("asunto", v("a"), "cuando", v("c")))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 200)
                        .con("cuerpo", Map.of("pendientes", v("pendientes"))));
    }
}
