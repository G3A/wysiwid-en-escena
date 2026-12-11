package ejemplo.talleres.permiso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import ejemplo.talleres.PostgresDePrueba;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;

/** Principio operacional de Permiso (design/concepts/Permiso.md) · ADR 0015. */
@ApplicationModuleTest
@Import(PostgresDePrueba.class)
class PermisoPrincipioOperacionalTest {

    @Autowired Permisos permisos;

    @Test
    void unPermisoOtorgadoSeTieneHastaQueSeRevoca() {
        var ana = UUID.randomUUID();

        assertThat(permisos.otorgado(ana, "publicar-talleres")).isEmpty();
        permisos.otorgar(ana, "publicar-talleres");
        assertThat(permisos.otorgado(ana, "publicar-talleres")).contains(new Otorgado(ana, "publicar-talleres"));
        permisos.revocar(ana, "publicar-talleres");
        assertThat(permisos.otorgado(ana, "publicar-talleres")).isEmpty();
    }

    @Test
    void otorgarDosVecesDejaUnSoloPermiso_yRevocarLoQueNoSeTieneNoCambiaNada() {
        var ana = UUID.randomUUID();
        permisos.otorgar(ana, "publicar-talleres");
        permisos.otorgar(ana, "publicar-talleres");
        permisos.revocar(ana, "administrar-permisos");

        assertThat(permisos.otorgado(ana, "publicar-talleres")).isPresent();
    }

    @Test
    void elPermisoEsDeSuTitularYDeNadieMas() {
        var ana = UUID.randomUUID();
        var beto = UUID.randomUUID();
        permisos.otorgar(ana, "publicar-talleres");

        assertThat(permisos.otorgado(beto, "publicar-talleres")).isEmpty();
        assertThat(permisos.otorgado(ana, "administrar-permisos")).isEmpty();
    }

    @Test
    void unNombreDePermisoMalFormadoLoRechazaLaBase() {
        assertThatThrownBy(() -> permisos.otorgar(UUID.randomUUID(), "Publicar Talleres; drop"))
                .isNotNull();
    }
}
