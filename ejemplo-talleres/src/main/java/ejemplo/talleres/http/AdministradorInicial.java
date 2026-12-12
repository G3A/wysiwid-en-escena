package ejemplo.talleres.http;

import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.motor.Motor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * ADR 0015. Alguien tiene que poder otorgar el primer permiso. Al arrancar, si el ambiente nombra a un administrador
 * inicial, entra un pedido {@code Web.recibir} de método {@code ARRANQUE} y la regla {@code OtorgarAdministradorInicial}
 * le otorga «administrar-permisos». Queda en el registro como cualquier otra acción. Ningún pedido HTTP puede traer
 * ese método: el adaptador solo atiende GET y POST.
 */
@Component
class AdministradorInicial implements ApplicationRunner {

    static final String METODO = "ARRANQUE";
    static final String RUTA = "/permisos/administrador-inicial";

    private final Motor motor;
    private final String administrador;

    AdministradorInicial(Motor motor, @Value("${talleres.identidad.administrador-inicial:}") String administrador) {
        this.motor = motor;
        this.administrador = administrador;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (administrador.isBlank()) {
            return;
        }
        motor.ejecutar(UUID.randomUUID(), "Web", "recibir",
                Map.of("metodo", METODO, "ruta", RUTA, "titular", UUID.fromString(administrador).toString()));
    }
}
