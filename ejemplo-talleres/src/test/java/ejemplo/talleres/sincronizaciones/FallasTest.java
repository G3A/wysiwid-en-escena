package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.sincronizaciones.Pedidos.pedir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * ADR 0007. Una acción que falla deja su intento en el registro, con la falla, aunque su transacción se revierta.
 * Control 8.26, requisito R5: toda acción, también la rechazada, queda registrada con su flujo y su procedencia.
 */
@SpringBootTest
@Import(PostgresDePrueba.class)
class FallasTest {

    @Autowired Motor motor;

    @Autowired ejemplo.talleres.permiso.Permisos permisos;

    /** Una persona con permiso para publicar talleres (ADR 0015). */
    private UUID organizador() {
        var o = UUID.randomUUID();
        permisos.otorgar(o, "publicar-talleres");
        return o;
    }

    @Test
    void unaAccionPedidaDesdeAfueraQueFallaQuedaRegistrada() {
        var flujo = UUID.randomUUID();

        assertThatThrownBy(() -> motor.ejecutar(flujo, "Cupo", "definir",
                Map.of("recurso", UUID.randomUUID(), "capacidad", -1)))
                .isInstanceOf(IllegalArgumentException.class);

        List<Registro> registro = motor.registro(flujo);
        assertThat(registro).singleElement().satisfies(r -> {
            assertThat(r.concepto() + "." + r.accion()).isEqualTo("Cupo.definir");
            assertThat(r.estado()).isEqualTo("fallida");
            assertThat(r.falla()).contains("capacidad negativa");
        });
    }

    @Test
    void unaAccionPedidaPorUnaReglaQueFallaQuedaRegistradaConSuRegla() {
        var flujo = new UUID[1];

        // El CHECK de catalogo.taller rechaza una capacidad negativa al escribir: la regla PublicarTaller falla.
        assertThatThrownBy(() -> {
            try {
                pedir(motor, "/talleres", organizador(),
                        Map.of("titulo", "Mal", "inicio", Instant.now().toString(), "capacidad", -3));
            } catch (ExecutionException e) {
                throw e.getCause();
            }
        }).isNotNull();

        await().atMost(Duration.ofSeconds(10)).until(() -> ultimoFlujoConFalla() != null);
        flujo[0] = ultimoFlujoConFalla();
        // Puede haber más de un intento si el reenvío alcanzó a correr (ADR 0005): todos fallan igual.
        assertThat(motor.registro(flujo[0]))
                .filteredOn(r -> "fallida".equals(r.estado()))
                .isNotEmpty()
                .allSatisfy(r -> {
                    assertThat(r.concepto() + "." + r.accion()).isEqualTo("Catalogo.publicar");
                    assertThat(r.regla()).isEqualTo("PublicarTaller");
                });
    }

    @Autowired org.springframework.jdbc.core.simple.JdbcClient jdbc;

    private UUID ultimoFlujoConFalla() {
        return jdbc.sql("""
                SELECT flujo FROM motor.ocurrencia
                 WHERE concepto = 'Catalogo' AND accion = 'publicar' AND entrada LIKE '%"titulo":"Mal"%'
                 ORDER BY registrada_en DESC LIMIT 1""").query(UUID.class).optional().orElse(null);
    }
}
