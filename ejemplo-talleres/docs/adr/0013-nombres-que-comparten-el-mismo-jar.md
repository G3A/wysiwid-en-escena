# 0013 · Nombres que comparten el mismo jar: qué puede chocar y cómo se evita

**Estado:** aceptada · 2026-12-11

## Contexto

Los módulos viven en un solo proyecto y un solo jar. Java no confunde dos clases con el mismo nombre en paquetes
distintos (`ejemplo.talleres.cupo.Recurso` y una hipotética `ejemplo.talleres.espera.Recurso` serían dos clases
diferentes), pero **otros espacios de nombres sí son compartidos**. Dos de ellos se comprobaron:

- dos beans cuyas clases tienen el mismo nombre simple en paquetes distintos: el proyecto compila, pero la aplicación no
  arranca (`ConflictingBeanDefinitionException`), porque Spring nombra cada bean con el nombre simple de su clase;
- dos migraciones `V1` en módulos distintos con un solo historial de Flyway: la aplicación no arranca (`Found more than
  one migration with version 1`).

## Decisión

Cada espacio de nombres compartido tiene un dueño o una regla, y una prueba:

| Espacio de nombres | ¿Compartido? | Regla | Verificación |
|---|---|---|---|
| Nombre completo de clase | No: el paquete lo separa | Paquete por módulo (ADR 0012) | El compilador |
| **Nombre simple de clase** (nombre de bean, nombre de entidad JPA en JPQL) | **Sí** | **Ningún nombre simple de clase se repite en el jar** | `EstructuraDelCodigoTest.ningunNombreSimpleDeClaseSeRepiteEnElJar` |
| Estado de otro módulo | Sí, el jar lo contiene | Las entidades no son públicas; los demás piden por la API del concepto | El compilador y `EstructuraDelCodigoTest` |
| **Versiones de migración** | **Sí, con un solo historial** | **Cada módulo migra desde `db/migration/<módulo>/` con su propio historial** (`flyway_schema_history_<módulo>`), con `spring.modulith.runtime.flyway-enabled: true` y `spring-modulith-runtime` en el classpath | `MigracionesPorModuloTest` |
| Esquemas de base de datos | Sí, una sola base | Un esquema por módulo, con el nombre del módulo (ADR 0002) | `SqlNoCruzaEsquemasTest` |
| **Nombre de regla** (parte de la clave de idempotencia, ADR 0006, y de la procedencia, ADR 0007) | **Sí**, en `motor.disparo` y `motor.ocurrencia` | Cada nombre de regla es único; el motor no arranca si se repite. Renombrar una regla deja su historia con el nombre anterior | Validación del motor al arrancar y `SincronizacionesTest.elMotorTieneLasVeinteReglasConNombresUnicos` |
| **Nombre de concepto en las reglas** | **Sí** | `Composicion` registra cada concepto una sola vez; registrar dos veces el mismo nombre falla al arrancar | Validación del registro de conceptos |
| Rutas HTTP | Sí | Son literales en las reglas que escuchan `Web.recibir`; el adaptador responde 404 a una ruta que ninguna regla escucha | `AdaptadorHttpTest` |
| Tipos de evento guardados en `event_publication` | Se guardan por nombre completo de clase | Hay uno solo, `CompletacionRegistrada`; no se renombra ni se mueve mientras haya publicaciones pendientes | Revisión (sin prueba automática) |
| Propiedades de configuración | Sí | Las propiedades propias de un módulo van bajo `talleres.<módulo>.*` | Hoy no hay ninguna; revisión |

### Qué es transversal y qué no

- **Transversal** es lo que usan varios módulos con el mismo significado. En este ejemplo hay una sola cosa: el
  vocabulario de reglas y el registro del motor (`Sincronizacion`, `Dsl`, `Conceptos`, `Registro`). Vive en un **módulo
  con nombre propio** (`motor`), no en un paquete `common` o `util` (ADR 0012), y los conceptos no dependen de él.
- **`ResultadoToma`, `ResultadoLiberacion` y `ResultadoDefinicion` no son transversales**: cada uno nombra los desenlaces
  de **una acción de un concepto** y forma parte de su vocabulario. Sacarlos del módulo obligaría a otros conceptos a ver
  el vocabulario de Cupo.
- Si algún día hiciera falta un tipo genérico (por ejemplo, `Resultado<T, E>`), iría en su propio módulo, con nombre
  propio y sin reglas de negocio.

### El estado de un concepto usado desde varias partes

- **Dentro de su módulo**, el estado lo maneja solo la clase del concepto (ADR 0012).
- **Desde otro módulo, nunca**: las entidades no son públicas, así que otro módulo ni siquiera compila si las usa.
- Si otro módulo necesita esos datos, los pide por las consultas del concepto dueño (ADR 0002). Si los necesita tanto
  que esas consultas se vuelven un pasamanos, hay que revisar el límite entre los conceptos, no compartir el estado.

## Alternativas descartadas

- **Generar los nombres de bean con el nombre completo de la clase** (`FullyQualifiedAnnotationBeanNameGenerator`):
  elimina el choque de beans, pero no el de nombres de entidad en JPQL, y deja dos clases con el mismo nombre visible en
  importaciones, trazas y registros. La regla de nombres únicos resuelve todo eso a la vez.
- **Numeración global de migraciones con un prefijo por módulo** (`V102__espera_…`): obliga a coordinar números entre
  módulos y no da un historial por módulo.
- **Un paquete `common` para los resultados**: ver «Qué es transversal y qué no».

## Consecuencias

- Una prueba de un solo módulo (`@ApplicationModuleTest`) ejecuta solo las migraciones de los módulos que arranca.
- Hay una tabla de historial de Flyway por módulo.

## Verificación

`EstructuraDelCodigoTest` (nombres simples únicos y entidades no públicas), la validación del motor al arrancar
(nombres de regla y de concepto) y
`MigracionesPorModuloTest` (un historial por módulo, con versiones propias). La regla de nombres únicos falla en unos
2 segundos, sin arrancar Spring.
