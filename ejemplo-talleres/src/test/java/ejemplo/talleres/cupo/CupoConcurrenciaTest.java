package ejemplo.talleres.cupo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class CupoConcurrenciaTest {

    @Autowired Cupos cupos;

    /** 50 personas compiten por 10 lugares al mismo tiempo: entran exactamente 10. */
    @Test
    void nuncaSeExcedeLaCapacidadBajoConcurrencia() throws Exception {
        var r = UUID.randomUUID();
        cupos.definir(r, 10);

        List<Callable<ResultadoToma>> tareas = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            tareas.add(() -> cupos.tomar(r, UUID.randomUUID()));
        }

        List<ResultadoToma> resultados = new ArrayList<>();
        try (var hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<ResultadoToma> f : hilos.invokeAll(tareas)) {
                resultados.add(f.get());
            }
        }

        assertThat(resultados).filteredOn(ResultadoToma.Tomado.class::isInstance).hasSize(10);
        assertThat(resultados).filteredOn(ResultadoToma.Agotado.class::isInstance).hasSize(40);
        assertThat(cupos.disponibles(r)).contains(0);
    }
}
