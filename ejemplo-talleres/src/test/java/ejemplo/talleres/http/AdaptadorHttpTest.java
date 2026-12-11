package ejemplo.talleres.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import ejemplo.talleres.IdentidadDePrueba;
import ejemplo.talleres.PostgresDePrueba;
import ejemplo.talleres.permiso.Permisos;
import ejemplo.talleres.espera.ListaDeEspera;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.json.JsonMapper;

/**
 * La aplicación completa por HTTP: cada pedido es Web.recibir y su respuesta, la de Web.responder (ADR 0007). Control
 * 8.29: es también la prueba de aceptación del flujo con identidad verificada (ADR 0015).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresDePrueba.class)
class AdaptadorHttpTest {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;
    @Autowired ListaDeEspera espera;
    @Autowired Permisos permisos;

    @Test
    void unaRutaQueNingunaReglaEscuchaRespondeNoEncontrado() {
        assertThat(mvc.post().uri("/nada").contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(404);
    }

    @Test
    void unaLecturaPorGetPasaPorLasReglas_ySinSuParametroRespondeNoEncontrado() throws Exception {
        var t = UUID.randomUUID();
        espera.anotar(t, UUID.randomUUID());

        var leido = mvc.get().uri("/espera").param("taller", t.toString()).exchange();
        assertThat(leido).hasStatus(200);
        assertThat(leido.getResponse().getHeader("X-Flujo")).isNotBlank();
        assertThat((java.util.List<?>) json.readValue(leido.getResponse().getContentAsString(), Map.class)
                .get("enEspera")).hasSize(1);

        // Sin «taller», ninguna regla puede responder: 404 inmediato, sin abrir flujo.
        assertThat(mvc.get().uri("/espera")).hasStatus(404);
    }

    @Test
    void flujoCompletoPorHttp() throws Exception {
        var inicio = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        var ana = UUID.randomUUID().toString();
        var beto = UUID.randomUUID().toString();

        var organizadora = UUID.randomUUID();
        permisos.otorgar(organizadora, "publicar-talleres");
        var publicado = mvc.post().uri("/talleres").header(HttpHeaders.AUTHORIZATION, portador(organizadora.toString()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("titulo", "Conceptos", "inicio", inicio.toString(), "capacidad", 1)))
                .exchange();
        assertThat(publicado).hasStatus(201);
        assertThat(publicado.getResponse().getHeader("X-Flujo")).isNotBlank();
        String taller = (String) json.readValue(publicado.getResponse().getContentAsString(), Map.class).get("taller");
        String cuerpo = json.writeValueAsString(Map.of("taller", taller));

        // El cupo se define por una regla, después de publicar: hasta entonces, 404.
        await().atMost(Duration.ofSeconds(10)).until(() -> inscribir(ana, cuerpo) == 201);
        assertThat(inscribir(ana, cuerpo)).isEqualTo(204);
        assertThat(inscribir(beto, cuerpo)).isEqualTo(409);
        await().atMost(Duration.ofSeconds(10)).until(() -> espera.enEspera(UUID.fromString(taller))
                .contains(UUID.fromString(beto)));

        assertThat(mvc.post().uri("/inscripciones/cancelar").header(HttpHeaders.AUTHORIZATION, portador(ana))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).hasStatus(204);

        // PromoverDesdeEspera → TomarAlPromovido inscriben a beto: su nueva toma es idempotente (204).
        await().atMost(Duration.ofSeconds(10)).until(() -> inscribir(beto, cuerpo) == 204);
    }

    private int inscribir(String solicitante, String cuerpo) {
        return mvc.post().uri("/inscripciones").header(HttpHeaders.AUTHORIZATION, portador(solicitante))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)
                .exchange().getResponse().getStatus();
    }

    private static String portador(String persona) {
        return "Bearer " + IdentidadDePrueba.token(UUID.fromString(persona));
    }
}
