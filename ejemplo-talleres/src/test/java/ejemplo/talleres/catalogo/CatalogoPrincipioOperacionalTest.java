package ejemplo.talleres.catalogo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

/** El módulo catalogo arranca solo: sin otros conceptos, sin motor y sin sincronizaciones. */
@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class CatalogoPrincipioOperacionalTest {

    @Autowired Talleres catalogo;

    @Test
    void loPublicadoSePuedeConsultar_yLoNoPublicadoNoTieneInicio() {
        var inicio = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        Publicado publicado = catalogo.publicar("Conceptos en Java", inicio, 20);

        assertThat(catalogo.inicio(publicado.oferta())).contains(inicio);
        assertThat(catalogo.inicio(UUID.randomUUID())).isEmpty();
    }
}
