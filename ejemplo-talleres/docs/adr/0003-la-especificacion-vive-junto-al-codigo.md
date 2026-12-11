# 0003 · La especificación de cada concepto vive en `design/concepts/` con el formato de sync-engine y coincide con el código

**Estado:** aceptada · 2026-12-11

## Contexto

Un concepto se describe con propósito, principio operacional, estado, acciones (con sus rechazos) y consultas. Si esa
descripción no tiene una forma fija, nadie puede revisarla con una herramienta; si nadie la compara con el código, miente
sin que se note. El ecosistema del patrón de conceptos y sincronizaciones ya tiene un formato para esto, con un
verificador: el de `mit-sdg/sync-engine`.

## Decisión

1. **Cada concepto tiene su especificación en `design/concepts/<Concepto>.md`** con el formato de sync-engine 1.2.0: un
   título y seis secciones fijas (`Purpose`, `Principle`, `Types`, `State`, `Actions`, `Queries`). Los títulos de las
   secciones van en inglés porque los exige el formato; todo el contenido va en español. Los nombres de acciones,
   consultas y campos son ASCII.
2. **El `package-info.java` solo enlaza a la especificación** y declara las dependencias del módulo: hay una sola fuente
   de verdad.
3. **`check-design` valida la forma** de las especificaciones, sin cargar código: secciones, firmas, ramas de cada
   acción, rechazos y tipos. Corre con Node 24 (`npx @mit-sdg/sync-engine@1.2.0 check-design design/concepts/*.md`).
4. **`ConformidadDeEspecificacionesTest` valida que cada especificación coincida con la clase de su concepto**, con estas
   correspondencias:
   - las acciones son los métodos públicos; las consultas, los `@Transactional(readOnly = true)`. Una consulta `_x` de la
     especificación es el método `x` en Java (el prefijo es la convención de sync-engine; en Java la marca es
     `readOnly`, que el motor usa para clasificar);
   - los parámetros tienen los mismos nombres y el mismo orden;
   - una acción `returns ()` sin rechazos es `void`; con resultado y sin rechazos, un `record` con esos campos; con
     rechazos, un tipo sellado con **un único caso de éxito** (esos campos) y **un caso sin campos por cada rechazo**,
     cuyo código es el nombre del caso en MAYÚSCULAS_CON_GUIONES (`Agotado` ↔ `AGOTADO`) (ADR 0004);
   - una consulta `optional` devuelve `Optional`, `many` una colección y `one` un valor; la fila son los componentes del
     registro o, si es un valor simple, un campo con el nombre de la consulta.
5. **El CI** (`.github/workflows/ejemplo-talleres.yml`) corre `check-design` y `mvn verify`.

## Alternativas descartadas

- **La especificación en el Javadoc del `package-info`**: no tiene forma verificable más allá de los nombres, y no
  describe estado ni rechazos.
- **El `.md` además del Javadoc**: dos especificaciones que pueden contradecirse sin que nada lo detecte.
- **Reglas de traducción flexibles** (por ejemplo, rechazos con datos en Java que la especificación no declara): cada
  excepción debilita lo que la prueba garantiza. Se prefirió ajustar el código al modelo de la especificación.
- **`sync-engine check`**, que compara la especificación con el código: solo entiende TypeScript. Su equivalente para
  Java es `ConformidadDeEspecificacionesTest`.

## Consecuencias

- Las especificaciones se leen y se revisan sin abrir el código, y se comparan con las de otros proyectos del ecosistema.
- Hay una segunda herramienta en el CI (Node 24 y el CLI de sync-engine, con versión fija).
- Las reglas de plural del formato son las del inglés: un plural en español que no siga esas reglas se declara con
  `alias` (por ejemplo, `alias Solicitud for Solicitudes` en `Web.md`).
- El formato no tiene un tipo para «mapa libre»: la entrada de `Web.recibir` y el cuerpo de `Web.responder` se declaran
  como tipos `opaque`.

## Verificación

- `check-design`: pasa con los seis conceptos y rechaza documentos rotos (sección renombrada, nombre con tilde, rama sin
  `returns` ni `refuses`, tipo no declarado).
- `ConformidadDeEspecificacionesTest`, una ejecución por concepto. Cambiar el código de un rechazo en la especificación
  sin cambiar el Java la hace fallar e indica la acción («rechazos de Cupo.tomar»).
