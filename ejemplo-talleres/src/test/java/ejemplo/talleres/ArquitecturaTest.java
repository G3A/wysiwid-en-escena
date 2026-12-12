package ejemplo.talleres;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * ADR 0001 · control 8.27 (principios de arquitectura segura): los conceptos no dependen de nada. Un defecto en uno no
 * alcanza el estado de otro, y cada uno se puede revisar por separado.
 */
class ArquitecturaTest {

    static final ApplicationModules MODULOS = ApplicationModules.of(TalleresApplication.class);

    /** Independencia de conceptos: falla si un módulo de concepto referencia a otro. */
    @Test
    void conceptosIndependientes() {
        MODULOS.verify();
    }

    /** Genera diagramas C4 (PlantUML) y fichas de cada módulo en target/spring-modulith-docs. */
    @Test
    void documentarModulos() {
        new Documenter(MODULOS).writeDocumentation();
    }
}
