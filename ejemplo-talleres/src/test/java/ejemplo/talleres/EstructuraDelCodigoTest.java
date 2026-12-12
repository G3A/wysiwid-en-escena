package ejemplo.talleres;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.RestController;

/** ADR 0012 y 0013. La estructura del código: qué va en cada paquete, qué no, y qué nombres no pueden repetirse. */
class EstructuraDelCodigoTest {

    static final String RAIZ = "ejemplo.talleres";
    static final String[] CONCEPTOS = {
            RAIZ + ".catalogo..", RAIZ + ".cupo..", RAIZ + ".espera..", RAIZ + ".recordatorio..", RAIZ + ".web..",
            RAIZ + ".permiso.." };

    static final JavaClasses CODIGO = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(RAIZ);

    @Test
    void laPersistenciaLaUsanSoloLosConceptosYElMotor() {
        noClasses().that().areNotAnnotatedWith(Service.class).and().resideOutsideOfPackage(RAIZ + ".motor..")
                .should().dependOnClassesThat().areAssignableTo(EntityManager.class)
                .because("el acceso al estado vive en la clase del concepto, junto a sus acciones")
                .check(CODIGO);
        noClasses().should().dependOnClassesThat().areAssignableTo(JdbcClient.class)
                .because("la persistencia del ejemplo es JPA; el SQL nativo pasa por EntityManager")
                .check(CODIGO);
    }

    @Test
    void lasEntidadesSonPrivadasDeSuModulo() {
        classes().that().areAnnotatedWith(Entity.class)
                .should().notBePublic()
                .because("el estado de un concepto no se expone: otros módulos usan sus acciones y consultas")
                .check(CODIGO);
    }

    @Test
    void soloElAdaptadorAtiendeHttp() {
        classes().that().areAnnotatedWith(RestController.class)
                .should().resideInAPackage(RAIZ + ".http..")
                .check(CODIGO);
        noClasses().that().resideInAnyPackage(CONCEPTOS)
                .or().resideInAnyPackage(RAIZ + ".motor..", RAIZ + ".sincronizaciones..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework.web..", "jakarta.servlet..")
                .because("ni los conceptos (tampoco Web), ni el motor, ni las reglas saben que existe HTTP")
                .check(CODIGO);
    }

    @Test
    void soloElMotorEscuchaEventos() {
        methods().that().areAnnotatedWith(TransactionalEventListener.class)
                .or().areAnnotatedWith(ApplicationModuleListener.class)
                .should().beDeclaredInClassesThat().resideInAPackage(RAIZ + ".motor")
                .check(CODIGO);
    }

    @Test
    void lasSincronizacionesSonDeclarativas() {
        noClasses().that().resideInAPackage(RAIZ + ".sincronizaciones")
                .should().accessClassesThat().resideInAnyPackage(CONCEPTOS)
                .because("las reglas son datos que ejecuta el motor: no llaman a ningún concepto (ADR 0005)")
                .check(CODIGO);
    }

    @Test
    void noHayPaquetesPorCapaTecnica() {
        noClasses().should().resideInAnyPackage(
                        "..controller..", "..service..", "..repository..", "..dto..", "..model..", "..entity..",
                        "..domain..", "..infrastructure..", "..adapter..", "..port..", "..util..", "..common..")
                .because("el código se divide por concepto, no por capa (ADR 0001 y 0012)")
                .check(CODIGO);
    }

    /**
     * ADR 0013. Java distingue dos clases iguales por su paquete, pero Spring nombra cada bean con el nombre simple de
     * su clase: dos {@code CupoRepositorio} en módulos distintos impiden que la aplicación arranque.
     */
    @Test
    void ningunNombreSimpleDeClaseSeRepiteEnElJar() {
        Map<String, List<String>> repetidos = CODIGO.stream()
                .filter(JavaClass::isTopLevelClass)
                .filter(c -> !c.getSimpleName().equals("package-info"))
                .collect(Collectors.groupingBy(JavaClass::getSimpleName,
                        Collectors.mapping(JavaClass::getName, Collectors.toList())))
                .entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        assertThat(repetidos).isEmpty();
    }
}
