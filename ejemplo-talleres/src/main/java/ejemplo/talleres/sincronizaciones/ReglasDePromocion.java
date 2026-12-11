package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.motor.Dsl.accion;
import static ejemplo.talleres.motor.Dsl.invocar;
import static ejemplo.talleres.motor.Dsl.v;

import ejemplo.talleres.motor.Sincronizacion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cuando se libera un lugar, el primero de la fila lo toma; si alguien llegó antes, vuelve a su puesto. Tres reglas,
 * una decisión cada una (ADR 0008).
 */
@Configuration(proxyBeanMethods = false)
class ReglasDePromocion {

    /** cuando Cupo.liberar(r) → Liberado entonces ListaDeEspera.extraerPrimero(r) */
    @Bean
    Sincronizacion promoverDesdeEspera() {
        return Sincronizacion.llamada("PromoverDesdeEspera")
                .cuando(accion("Cupo", "liberar").entrada("recurso", v("r")).salida("resultado", "Liberado"))
                .entonces(invocar("ListaDeEspera", "extraerPrimero").con("recurso", v("r")));
    }

    /** cuando Cupo.liberar(r) → Liberado y ListaDeEspera.extraerPrimero(r) → Extraido(s) entonces Cupo.tomar(r, s) */
    @Bean
    Sincronizacion tomarAlPromovido() {
        return Sincronizacion.llamada("TomarAlPromovido")
                .cuando(accion("Cupo", "liberar").entrada("recurso", v("r")).salida("resultado", "Liberado"),
                        accion("ListaDeEspera", "extraerPrimero").entrada("recurso", v("r"))
                                .salida("resultado", "Extraido").salida("solicitante", v("s")))
                .entonces(invocar("Cupo", "tomar").con("recurso", v("r")).con("solicitante", v("s")));
    }

    /**
     * cuando ListaDeEspera.extraerPrimero(r) → Extraido(s, orden) y Cupo.tomar(r, s) → Agotado
     * entonces ListaDeEspera.restituir(r, s, orden) — compensación con la acción inversa
     */
    @Bean
    Sincronizacion restituirSiNoSePromovio() {
        return Sincronizacion.llamada("RestituirSiNoSePromovio")
                .cuando(accion("ListaDeEspera", "extraerPrimero").entrada("recurso", v("r"))
                                .salida("resultado", "Extraido").salida("solicitante", v("s")).salida("orden", v("orden")),
                        accion("Cupo", "tomar").entrada("recurso", v("r")).entrada("solicitante", v("s"))
                                .salida("resultado", "Agotado"))
                .entonces(invocar("ListaDeEspera", "restituir")
                        .con("recurso", v("r")).con("solicitante", v("s")).con("orden", v("orden")));
    }
}
