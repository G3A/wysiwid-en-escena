package ejemplo.talleres.sincronizaciones;

import ejemplo.talleres.catalogo.Talleres;
import ejemplo.talleres.cupo.Cupos;
import ejemplo.talleres.espera.ListaDeEspera;
import ejemplo.talleres.motor.Conceptos;
import ejemplo.talleres.permiso.Permisos;
import ejemplo.talleres.recordatorio.Recordatorios;
import ejemplo.talleres.web.Solicitudes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Qué conceptos tiene la aplicación y con qué nombre los conocen las reglas. */
@Configuration(proxyBeanMethods = false)
class Composicion {

    @Bean
    Conceptos conceptos(Talleres catalogo, Cupos cupo, ListaDeEspera espera, Recordatorios recordatorio,
                        Solicitudes web, Permisos permiso) {
        return new Conceptos()
                .concepto("Web", web)
                .concepto("Catalogo", catalogo)
                .concepto("Cupo", cupo)
                .concepto("ListaDeEspera", espera)
                .concepto("Recordatorio", recordatorio)
                .concepto("Permiso", permiso);
    }
}
