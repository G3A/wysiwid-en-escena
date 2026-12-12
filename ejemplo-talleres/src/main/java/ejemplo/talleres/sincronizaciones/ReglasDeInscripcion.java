package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.motor.Dsl.accion;
import static ejemplo.talleres.motor.Dsl.invocar;
import static ejemplo.talleres.motor.Dsl.v;

import java.util.Map;

import ejemplo.talleres.motor.PatronDeAccion;
import ejemplo.talleres.motor.Sincronizacion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Inscribirse y cancelar por HTTP, con la respuesta que corresponde a cada desenlace. */
@Configuration(proxyBeanMethods = false)
class ReglasDeInscripcion {

    static final String INSCRIPCIONES = "/inscripciones";
    static final String CANCELACIONES = "/inscripciones/cancelar";

    private static PatronDeAccion pedido(String ruta) {
        return accion("Web", "recibir").entrada("ruta", ruta).salida("solicitud", v("w"));
    }

    /** cuando Web.recibir(POST /inscripciones, taller: r, solicitante: s) entonces Cupo.tomar(r, s) */
    @Bean
    Sincronizacion inscribirse() {
        return Sincronizacion.llamada("Inscribirse")
                .cuando(accion("Web", "recibir").entrada("metodo", "POST").entrada("ruta", INSCRIPCIONES)
                        .entrada("taller", v("r")).entrada("solicitante", v("s")))
                .entonces(invocar("Cupo", "tomar").con("recurso", v("r")).con("solicitante", v("s")));
    }

    @Bean
    Sincronizacion responderInscrito() {
        return Sincronizacion.llamada("ResponderInscrito")
                .cuando(pedido(INSCRIPCIONES),
                        accion("Cupo", "tomar").salida("resultado", "Tomado").salida("nueva", true))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 201).con("cuerpo", Map.of()));
    }

    @Bean
    Sincronizacion responderYaInscrito() {
        return Sincronizacion.llamada("ResponderYaInscrito")
                .cuando(pedido(INSCRIPCIONES),
                        accion("Cupo", "tomar").salida("resultado", "Tomado").salida("nueva", false))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 204).con("cuerpo", Map.of()));
    }

    @Bean
    Sincronizacion responderAgotado() {
        return Sincronizacion.llamada("ResponderAgotado")
                .cuando(pedido(INSCRIPCIONES), accion("Cupo", "tomar").salida("resultado", "Agotado"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 409)
                        .con("cuerpo", Map.of("error", "agotado", "detalle", "Quedaste en lista de espera")));
    }

    @Bean
    Sincronizacion responderTallerInexistente() {
        return Sincronizacion.llamada("ResponderTallerInexistente")
                .cuando(pedido(INSCRIPCIONES), accion("Cupo", "tomar").salida("resultado", "NoExiste"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 404)
                        .con("cuerpo", Map.of("error", "taller sin cupo definido")));
    }

    /** cuando una persona pide lugar (Web.recibir /inscripciones) y Cupo.tomar(r, s) → Agotado entonces ListaDeEspera.anotar(r, s) */
    @Bean
    Sincronizacion esperarSiAgotado() {
        return Sincronizacion.llamada("EsperarSiAgotado")
                .cuando(pedido(INSCRIPCIONES),
                        accion("Cupo", "tomar").entrada("recurso", v("r")).entrada("solicitante", v("s"))
                                .salida("resultado", "Agotado"))
                .entonces(invocar("ListaDeEspera", "anotar").con("recurso", v("r")).con("solicitante", v("s")));
    }

    /** cuando Web.recibir(POST /inscripciones/cancelar, taller: r, solicitante: s) entonces Cupo.liberar(r, s) */
    @Bean
    Sincronizacion cancelarInscripcion() {
        return Sincronizacion.llamada("CancelarInscripcion")
                .cuando(accion("Web", "recibir").entrada("metodo", "POST").entrada("ruta", CANCELACIONES)
                        .entrada("taller", v("r")).entrada("solicitante", v("s")))
                .entonces(invocar("Cupo", "liberar").con("recurso", v("r")).con("solicitante", v("s")));
    }

    /** Cancelar es idempotente: responde 204 haya tenido lugar o no. */
    @Bean
    Sincronizacion responderCancelado() {
        return Sincronizacion.llamada("ResponderCancelado")
                .cuando(pedido(CANCELACIONES), accion("Cupo", "liberar"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 204).con("cuerpo", Map.of()));
    }
}
