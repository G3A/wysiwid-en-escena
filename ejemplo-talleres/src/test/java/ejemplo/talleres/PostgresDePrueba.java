package ejemplo.talleres;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL 18 real en un contenedor; Spring Boot toma la conexión con @ServiceConnection. Trae también la identidad
 * de prueba, porque la aplicación no arranca sin su clave de firma (ADR 0015).
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(IdentidadDePrueba.class)
public class PostgresDePrueba {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18");
    }
}
