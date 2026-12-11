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

/** Publicar un taller por HTTP, solo con el permiso «publicar-talleres», y darle su cupo. */
@Configuration(proxyBeanMethods = false)
class ReglasDeCatalogo {

    static final String PUBLICAR = "publicar-talleres";

    private static PatronDeAccion publicacionPedida() {
        return accion("Web", "recibir")
                .entrada("metodo", "POST").entrada("ruta", "/talleres")
                .entrada("titulo", v("titulo")).entrada("inicio", v("inicio"))
                .entrada("capacidad", v("capacidad")).entrada("solicitante", v("quien"))
                .salida("solicitud", v("w"));
    }

    /**
     * cuando Web.recibir(POST /talleres, titulo, inicio, capacidad) por quien
     * donde Permiso.otorgado(quien, publicar-talleres) entonces Catalogo.publicar(…)
     */
    @Bean
    Sincronizacion publicarTaller() {
        return Sincronizacion.llamada("PublicarTaller")
                .cuando(publicacionPedida())
                .donde(consulta("Permiso", "otorgado").entrada("titular", v("quien")).entrada("permiso", PUBLICAR))
                .entonces(invocar("Catalogo", "publicar")
                        .con("titulo", v("titulo")).con("inicio", v("inicio")).con("capacidad", v("capacidad")));
    }

    /** ADR 0015: sin el permiso, 403 y no se publica nada. */
    @Bean
    Sincronizacion rechazarPublicacionSinPermiso() {
        return Sincronizacion.llamada("RechazarPublicacionSinPermiso")
                .cuando(publicacionPedida())
                .sinFilas(consulta("Permiso", "otorgado").entrada("titular", v("quien")).entrada("permiso", PUBLICAR))
                .entonces(invocar("Web", "responder").con("solicitud", v("w")).con("estado", 403)
                        .con("cuerpo", Map.of("error", "sin permiso", "permiso", PUBLICAR)));
    }

    /** cuando Web.recibir(/talleres) → s y Catalogo.publicar → t entonces Web.responder(s, 201, {taller: t}) */
    @Bean
    Sincronizacion responderTallerPublicado() {
        return Sincronizacion.llamada("ResponderTallerPublicado")
                .cuando(accion("Web", "recibir").entrada("ruta", "/talleres").salida("solicitud", v("s")),
                        accion("Catalogo", "publicar").salida("oferta", v("taller")))
                .entonces(invocar("Web", "responder")
                        .con("solicitud", v("s")).con("estado", 201).con("cuerpo", Map.of("taller", v("taller"))));
    }

    /** cuando Catalogo.publicar(capacidad: c) → oferta t entonces Cupo.definir(t, c) */
    @Bean
    Sincronizacion definirCupoAlPublicar() {
        return Sincronizacion.llamada("DefinirCupoAlPublicar")
                .cuando(accion("Catalogo", "publicar").entrada("capacidad", v("c")).salida("oferta", v("t")))
                .entonces(invocar("Cupo", "definir").con("recurso", v("t")).con("capacidad", v("c")));
    }
}
