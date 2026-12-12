# Decisiones de arquitectura de `ejemplo-talleres`

**Para empezar a leer:** el [0012](0012-estructura-del-codigo.md) da el mapa del código; los demás explican cada decisión.

Cada ADR registra una decisión de este ejemplo, por qué se tomó, qué se descartó y **qué prueba la verifica**.
Una decisión sin prueba que la haga cumplir se marca como tal.

| ADR | Decisión | Verificada por |
|---|---|---|
| [0001](0001-un-concepto-por-modulo.md) | Un concepto por módulo, sin dependencias: ni entre conceptos ni con el motor | `ArquitecturaTest` |
| [0002](0002-un-esquema-por-concepto.md) | Un esquema PostgreSQL por módulo; el SQL no cruza esquemas | `SqlNoCruzaEsquemasTest` |
| [0003](0003-la-especificacion-vive-junto-al-codigo.md) | La especificación vive en `design/concepts/` con el formato de sync-engine y coincide con el código | `check-design`, `ConformidadDeEspecificacionesTest` |
| [0004](0004-los-resultados-son-valores-sellados.md) | Los resultados son valores: un caso de éxito y un caso sin datos por cada rechazo | `ConformidadDeEspecificacionesTest` + pruebas de cada concepto |
| [0005](0005-las-reglas-se-evaluan-despues-del-commit.md) | Las sincronizaciones son reglas declarativas que ejecuta un motor, después del commit, con reenvío de las fallidas | `SincronizacionesTest`, `ReenvioTest` |
| [0006](0006-cada-disparo-tiene-clave-de-idempotencia.md) | Cada disparo tiene una clave de idempotencia en la misma transacción que su efecto | `CompensacionEIdempotenciaTest` |
| [0007](0007-la-causa-viaja-con-cada-accion.md) | Toda acción queda registrada con su flujo y su procedencia, también si falla; todo pedido externo entra por el concepto Web | `SincronizacionesTest`, `AdaptadorHttpTest`, `FallasTest` |
| [0008](0008-una-regla-que-no-logra-su-efecto-compensa.md) | Si una promoción no logra el lugar, otra regla compensa con la acción inversa | `CompensacionEIdempotenciaTest` |
| [0009](0009-capacidad-y-orden-se-deciden-en-la-accion-duena.md) | Capacidad y orden se deciden dentro de la acción dueña del estado | `CupoConcurrenciaTest` |
| [0010](0010-las-migraciones-van-solo-hacia-adelante.md) | Las migraciones van solo hacia adelante, numeradas por módulo, y las publicadas no cambian | `MigracionesPorModuloTest`, `MigracionesInmutablesTest` |
| [0011](0011-todo-el-trabajo-corre-en-hilos-virtuales.md) | Todo el trabajo de la aplicación corre en hilos virtuales | `HilosVirtualesTest` |
| [0012](0012-estructura-del-codigo.md) | Estructura del código: estilo, una clase por concepto, persistencia con JPA y nombres | `EstructuraDelCodigoTest` |
| [0013](0013-nombres-que-comparten-el-mismo-jar.md) | Nombres que comparten el mismo jar: beans, migraciones, reglas | `EstructuraDelCodigoTest`, `MigracionesPorModuloTest` |
| [0014](0014-el-desarrollo-seguro-se-declara-control-por-control-con-su-evidencia.md) | El desarrollo seguro (ISO/IEC 27001:2022, 8.25 a 8.34) se declara control por control, con su evidencia | `AplicabilidadTest`, `CodificacionSeguraTest`, `SinSecretosEnElRepositorioTest`, `DatosDePruebaSinteticosTest` |
| [0015](0015-la-identidad-sale-de-un-token-verificado-y-los-permisos-son-un-concepto.md) | La identidad sale de un token verificado y los permisos son un concepto | `IdentidadTest`, `PermisosPorReglasTest`, `PermisoPrincipioOperacionalTest` |
| [0016](0016-el-build-analiza-el-codigo-y-las-dependencias-y-se-detiene-ante-un-hallazgo.md) | El build analiza el código y las dependencias, y se detiene ante un hallazgo | `mvn verify` (SpotBugs), job `dependencias` del CI (OSV-Scanner) |

La [declaración de aplicabilidad](../seguridad/aplicabilidad.md) cruza estas decisiones con los controles del ciclo de
desarrollo seguro.

Formato: **Estado**, **Contexto**, **Decisión**, **Alternativas descartadas**, **Consecuencias** y **Verificación**.
