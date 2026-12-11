package ejemplo.talleres.espera;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class ListaDeEsperaPrincipioOperacionalTest {

    @Autowired ListaDeEspera espera;

    @Test
    void quienSeAnotaPrimeroSalePrimero() {
        var r = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();

        espera.anotar(r, a);
        espera.anotar(r, b);
        espera.anotar(r, a);   // idempotente: a conserva su lugar

        assertThat(espera.extraerPrimero(r)).isInstanceOfSatisfying(ResultadoExtraccion.Extraido.class,
                e -> assertThat(e.solicitante()).isEqualTo(a));
        assertThat(espera.extraerPrimero(r)).isInstanceOfSatisfying(ResultadoExtraccion.Extraido.class,
                e -> assertThat(e.solicitante()).isEqualTo(b));
        assertThat(espera.extraerPrimero(r)).isEqualTo(new ResultadoExtraccion.FilaVacia());
    }

    @Test
    void retirarSacaDeLaFila() {
        var r = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        espera.anotar(r, a);
        espera.anotar(r, b);

        espera.retirar(r, a);
        assertThat(espera.enEspera(r)).containsExactly(b);
    }

    @Test
    void restituirDevuelveAlSolicitanteASuPuestoOriginal() {
        var r = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        espera.anotar(r, a);
        espera.anotar(r, b);

        var extraido = (ResultadoExtraccion.Extraido) espera.extraerPrimero(r);
        espera.restituir(r, extraido.solicitante(), extraido.orden());
        espera.restituir(r, extraido.solicitante(), extraido.orden());   // idempotente

        assertThat(espera.enEspera(r)).containsExactly(a, b);
    }
}
