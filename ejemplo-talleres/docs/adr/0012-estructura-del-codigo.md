# 0012 · Estructura del código: estilo arquitectónico, paquetes, persistencia y nombres

**Estado:** aceptada · 2026-12-11

## Contexto

Los demás ADR deciden *qué* hace cada parte. Este decide **dónde va cada cosa en el código** y con qué herramienta se
persiste el estado, para que todos los módulos tengan la misma forma y esa forma se pueda verificar.

En el patrón de conceptos y sincronizaciones, un concepto es una unidad con **su estado y sus acciones**; las reglas
«cuando … entonces …» viven fuera, en las sincronizaciones. La estructura del código sigue esa división.

## Decisión

### 1. Estilo arquitectónico

Un **monolito modular de conceptos y sincronizaciones**:

- la unidad de modularidad es el **concepto** (ADR 0001), no la capa técnica;
- los conceptos no se conocen; las reglas que los unen viven juntas, en `sincronizaciones`;
- un solo despliegue y una sola base, con un esquema por módulo (ADR 0002);
- cada módulo es **vertical**: sus acciones, su lógica y el acceso a su estado están juntos.

### 2. Tipos de módulo

Cada paquete de primer nivel bajo `ejemplo.talleres` es un módulo de Spring Modulith, de uno de estos tipos:

| Tipo | Módulos | Qué contiene | Puede depender de |
|---|---|---|---|
| **Concepto** | `catalogo`, `cupo`, `espera`, `recordatorio`, `web`, `permiso` | Un concepto con propósito y principio operacional | nada |
| **Motor** | `motor` | Ejecuta y registra acciones, evalúa reglas (ADR 0005 y 0007) | nada |
| **Composición** | `sincronizaciones` | Registra los conceptos y declara las reglas | `motor` y todos los conceptos |
| **Adaptador** | `http` | Convierte pedidos HTTP en `Web.recibir` y devuelve `Web.responder` | `motor` |

### 3. Una clase por concepto

```text
design/concepts/<Concepto>.md   especificación con el formato de sync-engine (ADR 0003)

ejemplo/talleres/<concepto>/
├── package-info.java        enlace a la especificación y allowedDependencies = {}
├── <Concepto>.java          public  · @Service: acciones, consultas (readOnly) y acceso al estado, juntos
├── <Entidad>.java           sin public · @Entity: el estado del concepto, mapeado a su esquema
├── Resultado<Acción>.java   public  · sealed interface de records: los desenlaces de una acción (ADR 0004)
└── <Valor>.java             public  · record con su invariante, o el resultado de una acción sin rechazos
```

- **La clase del concepto** (`Cupos`, `ListaDeEspera`, `Recordatorios`, `Talleres`, `Solicitudes`) tiene las acciones y
  consultas de la especificación **y el acceso a su estado**, con `EntityManager`. No publica eventos ni conoce el motor:
  devuelve su resultado, y el motor lo registra.
- **Las entidades JPA no son públicas.** Solo las ve la clase de su concepto.
- **`sincronizaciones`**: `Composicion` registra cada concepto con su nombre (`Cupo`, `ListaDeEspera`, `Recordatorio`,
  `Catalogo`, `Web`), y las reglas se agrupan por tema en clases `Reglas<Tema>` (`ReglasDeInscripcion`,
  `ReglasDePromocion`…), con un bean `Sincronizacion` por regla. Ninguna clase de este módulo llama a un concepto.
- **`motor`**: el único módulo que escucha eventos y el único, además de los conceptos, que usa `EntityManager`.
- **`http`**: el único `@RestController`. Ni los conceptos (tampoco `Web`), ni el motor, ni las reglas conocen HTTP.

### 4. Persistencia con JPA

- **JPA (Hibernate) con `EntityManager`** en la clase del concepto. Consultas en JPQL, junto a la acción que las usa.
- `spring.jpa.hibernate.ddl-auto: validate`: el esquema lo crean las migraciones (ADR 0010); Hibernate solo verifica que
  los mapeos coincidan con él al arrancar.
- `spring.jpa.open-in-view: false`: ninguna consulta ocurre fuera de la transacción de una acción.
- Las funciones de PostgreSQL 18 se aprovechan a través de JPA:
  - ids **UUID v7**, generados por Hibernate con `@UuidGenerator(style = VERSION_7)`; las columnas conservan
    `DEFAULT uuidv7()` para inserciones hechas fuera de JPA;
  - la columna **generada virtual** `cupo.recurso.disponibles`, mapeada con `@Generated` para que Hibernate la relea
    después de escribir;
  - la restricción **`WITHOUT OVERLAPS`** de `cupo.turno`, que la base hace cumplir.
- **SQL nativo, solo para lo que JPA no expresa**, siempre por `EntityManager.createNativeQuery`, dentro de la clase del
  concepto o del motor, y con un comentario que diga por qué. Hoy hay dos casos: «insertar si no existe»
  (`ON CONFLICT DO NOTHING` en el registro de disparos del motor, ADR 0006) y el siguiente valor de una secuencia (el
  orden de llegada en `ListaDeEspera`).
- El registro de publicaciones de Spring Modulith sigue en JDBC (`spring-modulith-starter-jdbc`): comparte la
  transacción de JPA, porque `JpaTransactionManager` expone la misma conexión.

### 5. Lo que no se usa

- **Paquetes por capa técnica** (`controller`, `service`, `repository`, `dto`, `model`, `entity`, `domain`,
  `infrastructure`, `adapter`, `port`, `util`, `common`).
- **Repositorios de Spring Data**: separarían las consultas de las acciones que las usan y agregarían un tipo por
  concepto. Ver «Alternativas descartadas».
- **`JdbcClient` o `JdbcTemplate`** en el código de la aplicación: la persistencia es JPA, y el SQL nativo pasa por
  `EntityManager`.
- **DTO intermedios** e **interfaces con una sola implementación**.

### 6. Nombres

- El dominio se nombra **en español**, con el vocabulario de la especificación: `tomar`, `liberar`, `extraerPrimero`,
  `Extraido`, `Publicado`.
- La clase del concepto se nombra por el concepto o su plural (`Cupos`, `ListaDeEspera`, `Recordatorios`, `Talleres`).
  Las entidades, por lo que guardan (`Recurso`, `Asignacion`, `Inscripcion`, `Recordatorio`, `Taller`).
- Una regla se nombra por **la decisión que toma**, no por su mecanismo: `EsperarSiAgotado`, no `CupoAgotadoHandler`. El
  bean que la declara lleva el mismo nombre en minúscula inicial (`esperarSiAgotado`).
- Los nombres que comparten el jar (beans, versiones de migración, nombres de regla) los regula el ADR 0013.

### 7. Pruebas, recursos y documentos

- Las pruebas de un módulo van en su mismo paquete: `<Concepto>PrincipioOperacionalTest` para el principio operacional y
  `@ApplicationModuleTest` para arrancar solo ese módulo.
- Las pruebas de reglas arrancan la aplicación completa (`@SpringBootTest`) y hacen pedidos como el adaptador HTTP.
- Las pruebas de arquitectura van en el paquete raíz: `ArquitecturaTest`, `EstructuraDelCodigoTest`,
  `ConformidadDeEspecificacionesTest`, `SqlNoCruzaEsquemasTest`, `HilosVirtualesTest` y `MigracionesPorModuloTest`.
- Migraciones en `src/main/resources/db/migration/<módulo>/V<n>__<cambio>.sql` (ADR 0010 y 0013).
- Especificaciones en `design/concepts/`; decisiones en `docs/adr/`; CI en `.github/workflows/ejemplo-talleres.yml`.

### 8. Cuándo se separa un concepto en más clases

Si un concepto supera **7 operaciones públicas o unas 300 líneas**, su acceso al estado se separa en un paquete
`internal/` del mismo módulo, en una clase `<Concepto>Persistencia`. Es la única forma permitida de dividirlo, y se
decide por tamaño, no por gusto.

## Alternativas descartadas

- **Arquitectura por capas** (controlador → servicio → repositorio, para toda la aplicación): parte el código por técnica,
  y un cambio en un concepto toca tres paquetes compartidos.
- **Hexagonal, con puertos y adaptadores en cada concepto**: con una sola base, cada concepto tendría puertos con una
  única implementación. Lo que la hexagonal protege (que el dominio no dependa de la infraestructura) aquí lo cuidan la
  visibilidad de las entidades y la regla que impide que un concepto conozca HTTP.
- **Servicio + repositorio por concepto**: en un concepto pequeño, el servicio termina reenviando casi todas las llamadas
  al repositorio, y la decisión queda repartida en dos archivos.
- **Repositorios de Spring Data JPA**: son cómodos para CRUD, pero la acción y su consulta quedarían en archivos distintos,
  y las consultas derivadas del nombre del método esconden lo que se ejecuta. Con `EntityManager`, la acción, su
  consulta y su bloqueo se leen juntos.
- **SQL escrito con `JdbcClient` en vez de JPA**: aprovecharía mejor algunas funciones de PostgreSQL 18 (por ejemplo,
  `RETURNING OLD/NEW` para resolver una acción en una sola sentencia), pero se eligió JPA como estándar del equipo.
- **Una rebanada por acción** (`internal/command/<acción>`): conviene con muchas acciones; con 2 a 5 operaciones por
  módulo, triplicaría los archivos.

## Consecuencias

- Todos los módulos tienen la misma forma: quien entiende uno entiende los demás.
- La clase del concepto se lee de arriba abajo como la especificación, con la consulta de cada acción a la vista.
- Algunas decisiones que en SQL escrito serían una sola sentencia se resuelven con un bloqueo de fila y varias
  operaciones dentro de la misma transacción (ADR 0009).

## Verificación

`EstructuraDelCodigoTest` (ArchUnit, que ya trae Spring Modulith; no se declara en el `pom.xml` para no fijar una versión
distinta de la que usa Spring Modulith):
- solo las clases `@Service` de los conceptos y el motor usan `EntityManager`, y nadie usa `JdbcClient`;
- las entidades no son públicas;
- el único `@RestController` vive en `http`, y ni los conceptos, ni el motor, ni las reglas dependen de Spring Web o
  Servlet;
- solo el motor escucha eventos;
- `sincronizaciones` no llama a ningún concepto (las reglas son declarativas);
- no hay paquetes por capa técnica.

Al arrancar, `ddl-auto: validate` falla si un mapeo no coincide con el esquema, y el motor falla si una regla es
inválida (ADR 0005). Las dependencias entre módulos las verifica `ArquitecturaTest` (ADR 0001) y la forma del
especificación de cada concepto, `check-design` y `ConformidadDeEspecificacionesTest` (ADR 0003).
