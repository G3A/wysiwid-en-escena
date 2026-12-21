# Declaración de aplicabilidad: ciclo de desarrollo seguro

Controles **8.25 a 8.34** del Anexo A de ISO/IEC 27001:2022, aplicados a `ejemplo-talleres` ([ADR 0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md)).
Los títulos de los controles son resúmenes propios; el texto de la norma no se reproduce.

`AplicabilidadTest` verifica esta tabla en cada `mvn verify`: están los diez controles; los ADR y las evidencias
existen; cada prueba nombrada menciona su control; y lo que no aplica dice por qué. Las rutas de la columna
«Evidencia» son relativas a la raíz del repositorio.

## 1. Controles

| Control | Tema | Aplica | Cómo se cumple | ADR | Evidencia |
|---|---|---|---|---|---|
| 8.25 | Ciclo de desarrollo seguro | Sí | Ciclo definido: ADR → especificación → prueba que falla → código → PR → puertas del CI. Esta declaración se verifica sola. | [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md), [0016](../adr/0016-el-build-analiza-el-codigo-y-las-dependencias-y-se-detiene-ante-un-hallazgo.md) | `AplicabilidadTest`, `.github/workflows/ejemplo-talleres.yml`, `AGENTS.md` |
| 8.26 | Requisitos de seguridad de la aplicación | Sí | Requisitos R1 a R7 (sección 2), cada uno con su prueba. La identidad sale de un token verificado y los permisos son un concepto. | [0015](../adr/0015-la-identidad-sale-de-un-token-verificado-y-los-permisos-son-un-concepto.md) | `IdentidadTest`, `PermisosPorReglasTest`, `FallasTest`, `ejemplo-talleres/design/concepts/Permiso.md` |
| 8.27 | Arquitectura y principios de ingeniería seguros | Sí | Conceptos independientes, un esquema por concepto (mínimo alcance), denegar por omisión, autorización visible en la regla, falla cerrada sin clave. | [0001](../adr/0001-un-concepto-por-modulo.md), [0002](../adr/0002-un-esquema-por-concepto.md), [0015](../adr/0015-la-identidad-sale-de-un-token-verificado-y-los-permisos-son-un-concepto.md) | `ArquitecturaTest`, `SqlNoCruzaEsquemasTest`, `IdentidadTest` |
| 8.28 | Codificación segura | Sí | Consultas con texto fijo y parámetros; sin deserialización nativa ni procesos del sistema; sin criptografía débil; errores sin detalle al cliente; estado de solo lectura. SpotBugs con Find Security Bugs detiene el build. | [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md), [0016](../adr/0016-el-build-analiza-el-codigo-y-las-dependencias-y-se-detiene-ante-un-hallazgo.md) | `CodificacionSeguraTest`, `ejemplo-talleres/src/spotbugs/seguridad.xml`, `ejemplo-talleres/pom.xml` |
| 8.29 | Pruebas de seguridad en desarrollo y aceptación | Sí | Pruebas de seguridad por HTTP contra PostgreSQL real; análisis estático en `mvn verify`; SBOM revisado con OSV-Scanner en el CI. Las dos puertas se probaron con fallas a propósito. | [0015](../adr/0015-la-identidad-sale-de-un-token-verificado-y-los-permisos-son-un-concepto.md), [0016](../adr/0016-el-build-analiza-el-codigo-y-las-dependencias-y-se-detiene-ante-un-hallazgo.md) | `IdentidadTest`, `PermisosPorReglasTest`, `AdaptadorHttpTest`, `.github/workflows/ejemplo-talleres.yml`, `.github/dependabot.yml` |
| 8.30 | Desarrollo externalizado | Parcial | El repositorio es público: un aporte externo se trata como desarrollo externalizado. Entra solo por PR, con la plantilla, la revisión del dueño y las mismas puertas del CI. La protección de `main` son dos rulesets de GitHub, versionados: nadie se salta las puertas del CI, y el dueño, única persona del repositorio, puede saltarse la aprobación solo dentro de un PR; GitHub registra cada salto. Sigue parcial: sin una segunda persona no hay revisión independiente. | [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md) | `.github/CODEOWNERS`, `.github/pull_request_template.md`, `.github/workflows/ejemplo-talleres.yml`, `.github/rulesets/puertas.json`, `.github/rulesets/revision.json` |
| 8.31 | Separación de ambientes de desarrollo, prueba y producción | Parcial | Ninguna credencial está en el repositorio ni tiene valor por omisión: cada ambiente trae las suyas. Las pruebas corren en bases efímeras. El ejemplo no define ambientes productivos. | [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md) | `SinSecretosEnElRepositorioTest`, `ejemplo-talleres/src/main/resources/application.yml` |
| 8.32 | Gestión de cambios | Sí | Todo cambio entra por PR con su ADR y su prueba. Las migraciones publicadas no se editan: su huella SHA-256 se verifica. | [0010](../adr/0010-las-migraciones-van-solo-hacia-adelante.md), [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md) | `MigracionesInmutablesTest`, `ejemplo-talleres/src/test/resources/migraciones.sha256`, `.github/pull_request_template.md`, `.github/rulesets/puertas.json` |
| 8.33 | Información de prueba | Sí | Datos sintéticos creados al correr (identificadores aleatorios, una clave de firma nueva por corrida, base vacía en un contenedor). Sin volcados ni correos reales. | [0014](../adr/0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md) | `DatosDePruebaSinteticosTest`, `ejemplo-talleres/src/test/java/ejemplo/talleres/IdentidadDePrueba.java` |
| 8.34 | Protección de los sistemas durante pruebas de auditoría | No | No hay un sistema en operación que auditar: el ejemplo solo corre en bases efímeras creadas por cada prueba. Si se despliega, la auditoría se hace sobre una copia con datos sintéticos y con acceso de solo lectura acordado con el dueño. | | |

## 2. Requisitos de seguridad de la aplicación (control 8.26)

| Requisito | Qué exige | Dónde se cumple | Prueba |
|---|---|---|---|
| R1 | Nadie actúa en nombre de otro: el solicitante sale de un token firmado y vigente. El cliente no puede declararlo ni por cabecera ni por cuerpo. | `Identidad`, `AdaptadorHttp` | `IdentidadTest` |
| R2 | Publicar talleres y otorgar permisos exige el permiso correspondiente. Sin él, 403 y no ocurre nada. | `Permiso`, `ReglasDeCatalogo`, `ReglasDePermiso` | `PermisosPorReglasTest`, `PermisoPrincipioOperacionalTest` |
| R3 | Un secreto no se registra: el token no llega ni a `web.solicitud` ni a `motor.ocurrencia`. | `AdaptadorHttp` | `IdentidadTest` |
| R4 | Denegar por omisión: un pedido que ninguna regla atiende responde 404; uno que pediría identidad, 401. | `AdaptadorHttp`, `Motor.hayReglaPara` | `IdentidadTest`, `AdaptadorHttpTest` |
| R5 | Toda acción, también la rechazada o la fallida, queda registrada con su flujo y su procedencia. | `Motor` | `FallasTest`, `SincronizacionesTest` |
| R6 | La base rechaza lo que el negocio no admite, aunque una regla lo pida (capacidad negativa, nombre de permiso mal formado). | `CHECK` de cada migración | `FallasTest`, `PermisoPrincipioOperacionalTest` |
| R7 | Un error interno no se le muestra al cliente: 500 sin cuerpo y sin traza. | `AdaptadorHttp` | `CodificacionSeguraTest` |

## 3. Lo que esta declaración no cubre

- Los demás controles del Anexo A (organización, personas, proveedores, instalaciones) no tienen evidencia posible en
  este repositorio.
- Emitir tokens es trabajo de un proveedor de identidad externo; aquí solo se verifican.
- La protección de la rama `main` y la revisión obligatoria son configuraciones de GitHub. El repositorio versiona los
  rulesets que las definen (`.github/rulesets/`), pero no puede demostrar que estén aplicados: eso se comprueba en
  GitHub (`gh api repos/G3A/wysiwid-en-escena/rulesets`), y cada intento de cambiar `main`, con su resultado y los
  saltos de la aprobación, queda en `gh api repos/G3A/wysiwid-en-escena/rulesets/rule-suites`.
