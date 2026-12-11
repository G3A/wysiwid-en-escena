package ejemplo.talleres.http;

import static ejemplo.talleres.IdentidadDePrueba.token;
import static ejemplo.talleres.IdentidadDePrueba.tokenFalsificado;
import static ejemplo.talleres.IdentidadDePrueba.tokenVencido;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.cupo.Cupos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

/**
 * ADR 0015 · control 8.26 (requisitos de seguridad de la aplicación), 8.27 (principios: denegar por omisión y falla
 * cerrada) y 8.29 (pruebas de seguridad). Requisito R1: nadie actúa en nombre de otro. El solicitante sale de un token
 * firmado y vigente; el cliente no puede declararlo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class IdentidadTest {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;
    @Autowired Cupos cupos;
    @Autowired JdbcClient jdbc;

    @Test
    void sinTokenUnaRutaQuePideIdentidadResponde401() {
        var t = tallerConCupo();
        assertThat(inscribir(null, Map.of("taller", t.toString()))).isEqualTo(401);
    }

    @Test
    void laCabeceraXSolicitanteNoIdentificaANadie() {
        var t = tallerConCupo();
        var victima = UUID.randomUUID();

        int estado = mvc.post().uri("/inscripciones").header("X-Solicitante", victima.toString())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(Map.of("taller", t.toString())))
                .exchange().getResponse().getStatus();

        assertThat(estado).isEqualTo(401);
        assertThat(cupos.asignado(t, victima)).isFalse();
    }

    @Test
    void elCuerpoNoPuedeDeclararAlSolicitante() {
        var t = tallerConCupo();
        var ana = UUID.randomUUID();
        var victima = UUID.randomUUID();

        assertThat(inscribir(token(ana), Map.of("taller", t.toString(), "solicitante", victima.toString())))
                .isEqualTo(400);
        assertThat(cupos.asignado(t, victima)).isFalse();
        assertThat(cupos.asignado(t, ana)).isFalse();
    }

    @Test
    void unTokenFirmadoConOtraClaveResponde401() {
        var t = tallerConCupo();
        var ana = UUID.randomUUID();
        assertThat(inscribir(tokenFalsificado(ana), Map.of("taller", t.toString()))).isEqualTo(401);
        assertThat(cupos.asignado(t, ana)).isFalse();
    }

    @Test
    void unTokenVencidoResponde401() {
        var t = tallerConCupo();
        var ana = UUID.randomUUID();
        assertThat(inscribir(tokenVencido(ana), Map.of("taller", t.toString()))).isEqualTo(401);
        assertThat(cupos.asignado(t, ana)).isFalse();
    }

    @Test
    void conUnTokenValidoSeActuaComoSuTitular() {
        var t = tallerConCupo();
        var ana = UUID.randomUUID();
        assertThat(inscribir(token(ana), Map.of("taller", t.toString()))).isEqualTo(201);
        assertThat(cupos.asignado(t, ana)).isTrue();
    }

    /** Requisito R3: un secreto no se registra. El token no queda ni en web.solicitud ni en motor.ocurrencia. */
    @Test
    void elTokenNoQuedaEnLosRegistros() {
        var t = tallerConCupo();
        var ana = UUID.randomUUID();
        String jwt = token(ana);

        var respuesta = mvc.post().uri("/inscripciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(Map.of("taller", t.toString()))).exchange();
        assertThat(respuesta).hasStatus(201);
        var flujo = UUID.fromString(respuesta.getResponse().getHeader("X-Flujo"));

        var entradas = jdbc.sql("SELECT entrada FROM motor.ocurrencia WHERE flujo = :flujo")
                .param("flujo", flujo).query(String.class).list();
        assertThat(entradas).isNotEmpty().noneMatch(e -> e.contains(jwt));
        assertThat(entradas).anyMatch(e -> e.contains(ana.toString()));
        assertThat(jdbc.sql("SELECT count(*) FROM web.solicitud WHERE entrada LIKE :jwt")
                .param("jwt", "%" + jwt + "%").query(Long.class).single()).isZero();
    }

    @Test
    void unaRutaQueNingunaReglaEscuchaSigueRespondiendo404ConOSinToken() {
        assertThat(mvc.post().uri("/nada").contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(404);
        assertThat(mvc.post().uri("/nada").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(UUID.randomUUID()))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(404);
    }

    @Test
    void unaLecturaPublicaNoPideToken() {
        var t = tallerConCupo();
        assertThat(mvc.get().uri("/disponibles").param("taller", t.toString())).hasStatus(200);
    }

    /** El método ARRANQUE (administrador inicial) no se puede pedir desde afuera: el adaptador solo atiende GET y POST. */
    @Test
    void nadieSeHaceAdministradorPorHttp() {
        var intruso = UUID.randomUUID();
        var pedido = mvc.post().uri("/permisos/administrador-inicial")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(intruso))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo(Map.of("titular", intruso.toString())));
        assertThat(pedido).hasStatus(404);
        assertThat(mvc.put().uri("/permisos/administrador-inicial").contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(Map.of("titular", intruso.toString())))).hasStatus(405);
    }

    /** Control 8.27, principio de falla cerrada: sin una clave de al menos 256 bits la aplicación no arranca. */
    @Test
    void conUnaClaveCortaLaIdentidadNoSeConstruye() {
        String corta = Base64.getEncoder().encodeToString(new byte[16]);
        assertThatThrownBy(() -> new Identidad(corta)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits");
    }

    private UUID tallerConCupo() {
        var t = UUID.randomUUID();
        cupos.definir(t, 5);
        return t;
    }

    private int inscribir(String jwt, Map<String, Object> datos) {
        var pedido = mvc.post().uri("/inscripciones").contentType(MediaType.APPLICATION_JSON).content(cuerpo(datos));
        if (jwt != null) {
            pedido = pedido.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
        }
        return pedido.exchange().getResponse().getStatus();
    }

    private String cuerpo(Map<String, Object> datos) {
        return json.writeValueAsString(datos);
    }
}
