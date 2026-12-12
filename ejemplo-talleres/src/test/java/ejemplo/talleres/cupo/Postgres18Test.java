package ejemplo.talleres.cupo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;

/** Verifica las funciones de PostgreSQL 18 que usa el esquema del concepto. */
@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class Postgres18Test {

    @Autowired JdbcClient jdbc;
    @Autowired Cupos cupos;

    @Test
    void elServidorEsPostgres18() {
        String version = jdbc.sql("SHOW server_version").query(String.class).single();
        assertThat(version).startsWith("18");
    }

    @Test
    void lasAsignacionesUsanUuidVersion7() {
        var r = UUID.randomUUID();
        cupos.definir(r, 1);
        cupos.tomar(r, UUID.randomUUID());

        Integer version = jdbc.sql("SELECT uuid_extract_version(id) FROM cupo.asignacion WHERE recurso = :r")
                .param("r", r).query(Integer.class).single();
        assertThat(version).isEqualTo(7);
    }

    @Test
    void disponiblesEsUnaColumnaGeneradaVirtual() {
        String tipo = jdbc.sql("""
                SELECT attgenerated FROM pg_attribute
                 WHERE attrelid = 'cupo.recurso'::regclass AND attname = 'disponibles'
                """).query(String.class).single();
        assertThat(tipo).isEqualTo("v");   // 'v' = virtual, 's' = almacenada
    }

    @Test
    void unaPersonaNoPuedeTenerDosTurnosQueSeCrucen() {
        var persona = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO cupo.turno VALUES (:p, :r, tstzrange('2026-12-15 09:00Z', '2026-12-15 11:00Z'))
                """).param("p", persona).param("r", UUID.randomUUID()).update();

        // Contiguo: permitido (los rangos son semiabiertos).
        jdbc.sql("""
                INSERT INTO cupo.turno VALUES (:p, :r, tstzrange('2026-12-15 11:00Z', '2026-12-15 12:00Z'))
                """).param("p", persona).param("r", UUID.randomUUID()).update();

        // Cruzado: rechazado por PRIMARY KEY (..., vigencia WITHOUT OVERLAPS).
        assertThatThrownBy(() -> jdbc.sql("""
                INSERT INTO cupo.turno VALUES (:p, :r, tstzrange('2026-12-15 10:30Z', '2026-12-15 11:30Z'))
                """).param("p", persona).param("r", UUID.randomUUID()).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
