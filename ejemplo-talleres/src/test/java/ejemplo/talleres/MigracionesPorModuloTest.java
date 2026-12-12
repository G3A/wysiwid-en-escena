package ejemplo.talleres;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * ADR 0013. Cada módulo migra su esquema desde db/migration/&lt;módulo&gt; con su propio historial, así que las versiones
 * (V1, V2…) son de cada módulo y no chocan entre sí.
 */
@SpringBootTest
@Import(PostgresDePrueba.class)
class MigracionesPorModuloTest {

    @Autowired JdbcClient jdbc;

    @Test
    void cadaModuloConMigracionesTieneSuPropioHistorial() {
        var historiales = jdbc.sql("""
                SELECT table_name FROM information_schema.tables
                 WHERE table_name LIKE 'flyway_schema_history_%' ORDER BY table_name
                """).query(String.class).list();

        assertThat(historiales).containsExactly(
                "flyway_schema_history_catalogo",
                "flyway_schema_history_cupo",
                "flyway_schema_history_espera",
                "flyway_schema_history_motor",
                "flyway_schema_history_permiso",
                "flyway_schema_history_recordatorio",
                "flyway_schema_history_web");
    }

    @Test
    void lasVersionesSonDeCadaModulo() {
        var versionesDeEspera = jdbc.sql("""
                SELECT version FROM flyway_schema_history_espera WHERE success ORDER BY installed_rank
                """).query(String.class).list();
        assertThat(versionesDeEspera).contains("1", "2");   // V1__espera y V2__restituir, sin chocar con el V1 de los demás
    }
}
