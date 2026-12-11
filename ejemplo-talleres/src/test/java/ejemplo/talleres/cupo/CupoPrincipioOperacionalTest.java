package ejemplo.talleres.cupo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

/** El módulo cupo arranca solo: sin otros conceptos, sin motor y sin sincronizaciones. */
@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class CupoPrincipioOperacionalTest {

    @Autowired Cupos cupos;

    @Test
    void lasPrimerasNTomasEntranYLaSiguienteFalla_yLiberarDevuelveElLugar() {
        var r = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var c = UUID.randomUUID();
        cupos.definir(r, 2);

        assertThat(cupos.tomar(r, a)).isEqualTo(new ResultadoToma.Tomado(1, true));
        assertThat(cupos.tomar(r, b)).isEqualTo(new ResultadoToma.Tomado(2, true));
        assertThat(cupos.tomar(r, c)).isEqualTo(new ResultadoToma.Agotado());

        cupos.liberar(r, a);
        assertThat(cupos.tomar(r, c)).isInstanceOf(ResultadoToma.Tomado.class);
        assertThat(cupos.disponibles(r)).contains(0);
    }

    @Test
    void tomarEsIdempotente() {
        var r = UUID.randomUUID();
        var a = UUID.randomUUID();
        cupos.definir(r, 3);

        cupos.tomar(r, a);
        assertThat(cupos.tomar(r, a)).isEqualTo(new ResultadoToma.Tomado(1, false));
        assertThat(cupos.disponibles(r)).contains(2);
    }

    @Test
    void liberarSinAsignacionNoCambiaNada() {
        var r = UUID.randomUUID();
        cupos.definir(r, 1);

        assertThat(cupos.liberar(r, UUID.randomUUID())).isEqualTo(new ResultadoLiberacion.NoAsignado());
        assertThat(cupos.disponibles(r)).contains(1);
    }

    @Test
    void definirPorDebajoDeLoAsignadoSeRechazaSinCambiarNada() {
        var r = UUID.randomUUID();
        cupos.definir(r, 2);
        cupos.tomar(r, UUID.randomUUID());
        cupos.tomar(r, UUID.randomUUID());

        assertThat(cupos.definir(r, 1))
                .isEqualTo(new ResultadoDefinicion.PorDebajoDeAsignados());
        assertThat(cupos.disponibles(r)).contains(0);   // no cambió nada
    }

    @Test
    void capacidadNegativaSeRechazaAntesDeLlegarALaBase() {
        assertThatThrownBy(() -> new Capacidad(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unRecursoSinCapacidadDefinidaNoExisteParaElConcepto() {
        var r = UUID.randomUUID();
        assertThat(cupos.tomar(r, UUID.randomUUID())).isEqualTo(new ResultadoToma.NoExiste());
        assertThat(cupos.disponibles(r)).isEmpty();
    }
}
