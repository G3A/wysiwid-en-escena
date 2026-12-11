package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.motor.Dsl.accion;
import static ejemplo.talleres.motor.Dsl.consulta;
import static ejemplo.talleres.motor.Dsl.invocar;
import static ejemplo.talleres.motor.Dsl.v;

import java.time.Duration;

import ejemplo.talleres.motor.Sincronizacion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Recordar la asistencia a quien tiene lugar, y dejar de recordarla si lo libera. */
@Configuration(proxyBeanMethods = false)
class ReglasDeRecordatorio {

    static final Duration ANTICIPACION = Duration.ofHours(24);

    /**
     * cuando Cupo.tomar(r, s) → Tomado(nueva)
     * donde Catalogo.inicio(r) → inicio, cuando = inicio − 24 h
     * entonces Recordatorio.programar(s, r, cuando)
     */
    @Bean
    Sincronizacion recordarAsistencia() {
        return Sincronizacion.llamada("RecordarAsistencia")
                .cuando(accion("Cupo", "tomar").entrada("recurso", v("r")).entrada("solicitante", v("s"))
                        .salida("resultado", "Tomado").salida("nueva", true))
                .donde(consulta("Catalogo", "inicio").entrada("oferta", v("r")).salida("inicio", v("inicio")))
                .calcular("cuando", m -> m.instante("inicio").minus(ANTICIPACION))
                .entonces(invocar("Recordatorio", "programar")
                        .con("destinatario", v("s")).con("asunto", v("r")).con("cuando", v("cuando")));
    }

    /** cuando Cupo.liberar(r, s) → Liberado entonces Recordatorio.cancelar(s, r) */
    @Bean
    Sincronizacion cancelarRecordatorio() {
        return Sincronizacion.llamada("CancelarRecordatorio")
                .cuando(accion("Cupo", "liberar").entrada("recurso", v("r")).entrada("solicitante", v("s"))
                        .salida("resultado", "Liberado"))
                .entonces(invocar("Recordatorio", "cancelar").con("destinatario", v("s")).con("asunto", v("r")));
    }
}
