package ejemplo.talleres.recordatorio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class RecordatorioPrincipioOperacionalTest {

    @Autowired Recordatorios recordatorios;

    @Test
    void unRecordatorioProgramadoVenceEnSuFecha_salvoQueSeCancele() {
        var d = UUID.randomUUID();
        var x = UUID.randomUUID();
        var y = UUID.randomUUID();
        var t = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        recordatorios.programar(d, x, t);
        recordatorios.programar(d, y, t);
        recordatorios.cancelar(d, y);

        assertThat(recordatorios.vencidos(t.minusSeconds(1)))
                .noneMatch(p -> p.destinatario().equals(d));
        assertThat(recordatorios.vencidos(t))
                .filteredOn(p -> p.destinatario().equals(d))
                .extracting(Pendiente::asunto)
                .containsExactly(x);
    }
}
