package ejemplo.talleres.sincronizaciones;

import static ejemplo.talleres.sincronizaciones.Pedidos.pedir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.IdentidadDePrueba;
import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.motor.Motor;
import ejemplo.talleres.motor.Registro;
import ejemplo.talleres.permiso.Permisos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * ADR 0015 · control 8.26 (requisitos de seguridad) y 8.29 (pruebas de seguridad). Requisito R2: solo quien tiene el
 * permiso publica talleres u otorga permisos. La autorización es una consulta del «donde» y queda en el registro.
 */
@SpringBootTest
@Import(PostgresDePrueba.class)
class PermisosPorReglasTest {

    static final Duration PLAZO = Duration.ofSeconds(10);

    @Autowired Motor motor;
    @Autowired Permisos permisos;
    @Autowired JdbcClient jdbc;

    @Test
    void sinPermisoPublicarResponde403YNoPublicaNada() throws Exception {
        var r = pedir(motor, "/talleres", UUID.randomUUID(), taller());

        assertThat(r.estado()).isEqualTo(403);
        assertThat(r.cuerpo()).containsEntry("permiso", "publicar-talleres");
        assertThat(motor.registro(r.flujo())).extracting(Registro::concepto).doesNotContain("Catalogo");
    }

    @Test
    void conPermisoPublicarResponde201() throws Exception {
        var org = UUID.randomUUID();
        permisos.otorgar(org, "publicar-talleres");

        assertThat(pedir(motor, "/talleres", org, taller()).estado()).isEqualTo(201);
    }

    @Test
    void quienNoAdministraPermisosNoPuedeOtorgarselos() throws Exception {
        var intruso = UUID.randomUUID();

        var r = pedir(motor, "/permisos", intruso, Map.of("titular", intruso.toString(), "permiso", "publicar-talleres"));

        assertThat(r.estado()).isEqualTo(403);
        assertThat(permisos.otorgado(intruso, "publicar-talleres")).isEmpty();
    }

    @Test
    void elAdministradorOtorgaYElOtorgamientoQuedaRegistradoConSuRegla() throws Exception {
        var org = UUID.randomUUID();
        await().atMost(PLAZO).until(() -> permisos.otorgado(IdentidadDePrueba.ADMINISTRADOR, "administrar-permisos")
                .isPresent());

        var r = pedir(motor, "/permisos", IdentidadDePrueba.ADMINISTRADOR,
                Map.of("titular", org.toString(), "permiso", "publicar-talleres"));

        assertThat(r.estado()).isEqualTo(204);
        assertThat(permisos.otorgado(org, "publicar-talleres")).isPresent();
        assertThat(motor.registro(r.flujo())).extracting(Registro::concepto, Registro::accion, Registro::regla)
                .contains(tuple("Permiso", "otorgar", "OtorgarPermiso"));
        assertThat(pedir(motor, "/talleres", org, taller()).estado()).isEqualTo(201);
    }

    @Test
    void elAdministradorInicialLoOtorgaUnaReglaAlArrancar() {
        await().atMost(PLAZO).until(() -> permisos.otorgado(IdentidadDePrueba.ADMINISTRADOR, "administrar-permisos")
                .isPresent());
        var reglas = jdbc.sql("""
                        SELECT regla FROM motor.ocurrencia
                         WHERE concepto = 'Permiso' AND accion = 'otorgar' AND entrada LIKE :titular""")
                .param("titular", "%" + IdentidadDePrueba.ADMINISTRADOR + "%")
                .query(String.class).list();
        assertThat(reglas).contains("OtorgarAdministradorInicial");
    }

    private static Map<String, Object> taller() {
        return Map.of("titulo", "Seguridad", "inicio",
                Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString(), "capacidad", 2);
    }
}
