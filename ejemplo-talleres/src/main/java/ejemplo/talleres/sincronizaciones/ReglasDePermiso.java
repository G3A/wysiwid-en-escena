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
 * ADR 0015 · control 8.26. Quién puede otorgar permisos: solo quien tiene «administrar-permisos». La autorización es
 * una consulta del «donde», visible en la regla, y no un filtro escondido delante de ella.
 */
@Configuration(proxyBeanMethods = false)
class ReglasDePermiso {

    static final String PERMISOS = "/permisos";
    static final String ADMINISTRAR = "administrar-permisos";
    static final String ARRANQUE = "/permisos/administrador-inicial";

    private static PatronDeAccion otorgamientoPedido() {
        return accion("Web", "recibir").entrada("metodo", "POST").entrada("ruta", PERMISOS)
                .entrada("titular", v("t")).entrada("permiso", v("p")).entrada("solicitante", v("s"))
                .salida("solicitud", v("w"));
    }

    /** cuando POST /permisos (titular t, permiso p) por s donde Permiso.otorgado(s, administrar-permisos) entonces Permiso.otorgar(t, p) */
    @Bean
    Sincronizacion otorgarPermiso() {
        return Sincronizacion.llamada("OtorgarPermiso")
                .cuando(otorgamientoPedido())
                .donde(consulta("Permiso", "otorgado").entrada("titular", v("s")).entrada("permiso", ADMINISTRAR))
                .entonces(invocar("Permiso", "otorgar").con("titular", v("t")).con("permiso", v("p")));
    }

    @Bean
    Sincronizacion responderPermisoOtorgado() {
        return Sincronizacion.llamada("ResponderPermisoOtorgado")
                .cuando(accion("Web", "recibir").entrada("ruta", PERMISOS).salida("solicitud", v("w")),
                        accion("Permiso", "otorgar"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 204).con("cuerpo", Map.of()));
    }

    /** cuando POST /permisos por s y Permiso.otorgado(s, administrar-permisos) no tiene filas entonces Web.responder(403) */
    @Bean
    Sincronizacion rechazarOtorgarSinPermiso() {
        return Sincronizacion.llamada("RechazarOtorgarSinPermiso")
                .cuando(otorgamientoPedido())
                .sinFilas(consulta("Permiso", "otorgado").entrada("titular", v("s")).entrada("permiso", ADMINISTRAR))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 403)
                        .con("cuerpo", Map.of("error", "sin permiso", "permiso", ADMINISTRAR)));
    }

    /** cuando Web.recibir(ARRANQUE, titular t) entonces Permiso.otorgar(t, administrar-permisos) */
    @Bean
    Sincronizacion otorgarAdministradorInicial() {
        return Sincronizacion.llamada("OtorgarAdministradorInicial")
                .cuando(accion("Web", "recibir").entrada("metodo", "ARRANQUE").entrada("ruta", ARRANQUE)
                        .entrada("titular", v("t")))
                .entonces(invocar("Permiso", "otorgar").con("titular", v("t")).con("permiso", ADMINISTRAR));
    }

    @Bean
    Sincronizacion responderAdministradorInicial() {
        return Sincronizacion.llamada("ResponderAdministradorInicial")
                .cuando(accion("Web", "recibir").entrada("metodo", "ARRANQUE").entrada("ruta", ARRANQUE)
                                .salida("solicitud", v("w")),
                        accion("Permiso", "otorgar"))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 204).con("cuerpo", Map.of()));
    }
}
