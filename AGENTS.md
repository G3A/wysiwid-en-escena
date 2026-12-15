# AGENTS.md — wysiwid-en-escena

Instrucciones para agentes de código (Claude Code y otros) que trabajen en este repositorio. Son las reglas acordadas
con el dueño del repo; si algo aquí contradice un pedido explícito del usuario, pregunta antes de actuar.

## Qué hay en el repo

| Ruta | Qué es |
|---|---|
| `index.html`, `README.md` | La guía interactiva del patrón WYSIWID (publicada en GitHub Pages). |
| `docs/conceptos-en-el-diseno-de-software-guia.pdf` | Guía de estudio en PDF: ideas de *The Essence of Software* aplicadas a Java 25. |
| `docs/fuente/` | Fuente de la guía: `guia.plantilla.html` y `construir.py`, que incrusta el código real del ejemplo. |
| `docs/gobernanza-ia/` | Gobernanza de la IA: árbol de decisión (`arbol-de-decision.html`), visor de auditoría (`visor-auditoria.html`) y recorrido de 32 pasos (`recorrido.html`), páginas sin servidor, con sus pruebas en `pruebas/` y la fuente del recorrido en `fuente/`. **Antes de tocar algo ahí, lee su `ESTADO.md`**: estado, decisiones, entorno y pendientes. |
| `ejemplo-talleres/` | Ejemplo validado: Java 25 · Spring Boot 4.2.0 · Spring Modulith 2.2.0 · JPA (Hibernate 7.4) · PostgreSQL 18. |
| `ejemplo-talleres/docs/adr/` | Las 16 decisiones de arquitectura, cada una con la prueba que la verifica. Empieza por la 0012. |
| `ejemplo-talleres/docs/seguridad/aplicabilidad.md` | Declaración de aplicabilidad de ISO/IEC 27001:2022, controles 8.25 a 8.34, con su evidencia (ADR 0014). |
| `ejemplo-talleres/design/concepts/` | Especificaciones de los 6 conceptos con el formato de sync-engine. |
| `.github/workflows/ejemplo-talleres.yml` | CI: `check-design`, `mvn verify` (pruebas, SpotBugs, SBOM) y OSV-Scanner sobre el SBOM. |
| `.github/workflows/gobernanza-ia.yml` | CI de `docs/gobernanza-ia/`: todas sus pruebas (Node, Chrome, Firefox y Docker); falla si se salta alguna. |
| `.github/CODEOWNERS`, `.github/pull_request_template.md`, `.github/dependabot.yml` | Gobierno de cambios (controles 8.30 y 8.32) y actualizaciones de dependencias. |

## Reglas de idioma

- Todo texto en español va en **español latinoamericano neutro con tuteo**. Prohibidos el voseo (`podés`, `hacé`…) y
  las formas peninsulares (`vosotros`, `ordenador`, `vale`…). Al terminar un documento largo, búscalas con `grep`.
- Excepción obligada: los títulos de sección de `design/concepts/*.md` van en inglés porque los exige el formato de
  sync-engine; el contenido, en español. Los nombres de acciones, consultas y campos son ASCII.

## Reglas de contenido y publicación

- **El repo es público.** No incluyas nada interno de terceros: ni nombres, ni rutas, ni código, ni texto de proyectos
  privados que se hayan usado como referencia. Las ideas tomadas de ellos se reescriben con palabras propias.
- **Derechos de autor:** la guía es material original, no una traducción de *The Essence of Software*. No reproduzcas
  pasajes del libro ni del paper; resume con palabras propias y cita la fuente.
- **No hagas commit ni push sin que el usuario lo pida.** Si lo pide, la rama la decide él.
- **Autor de los commits: solo la dirección noreply de GitHub** (`Gustavo A <4855379+G3A@users.noreply.github.com>`),
  nunca el correo de la configuración global de git de la máquina. El repositorio la fija en su `.git/config`; antes de
  cada commit comprueba `git config user.email`, y antes de cada push, que ningún commit nuevo tenga otro correo
  (`git log origin/main..HEAD --format='%ae %ce' | sort -u`). Si aparece otro, no subas nada y avisa al dueño.
- Cuando atribuyas una idea, di de dónde viene de verdad (libro, paper, sync-engine o *sagas*). Si no lo verificaste,
  dilo.

## Reglas de arquitectura del ejemplo (resumen; el detalle está en los ADR)

- **Fidelidad al paper** (Meng y Jackson, 2025): conceptos independientes, sincronizaciones **declarativas**
  `cuando / donde / entonces` que ejecuta un motor, registro de cada acción con su flujo y su procedencia, y un concepto
  `Web` por donde entra y sale todo pedido, escritura o lectura.
- **Los conceptos no dependen de nada**: ni de otros conceptos ni del motor (`allowedDependencies = {}`). El módulo
  `sincronizaciones` solo registra conceptos y declara reglas; nunca llama a un concepto.
- **Una clase por concepto** con sus acciones, consultas (`@Transactional(readOnly = true)`) y acceso al estado con
  `EntityManager`. Entidades JPA **sin `public`**. Sin Spring Data, sin `JdbcClient` en `src/main`, sin capas técnicas.
- **SQL nativo** solo para lo que JPA no expresa (`ON CONFLICT`, `nextval`), por `EntityManager` y con un comentario.
- **Resultados**: un único caso de éxito por acción y un caso **sin datos** por cada rechazo; el código del rechazo es
  el nombre del caso en MAYÚSCULAS_CON_GUIONES (`Agotado` ↔ `AGOTADO`).
- **Hilos virtuales siempre**: nada de `new Thread`, pools fijos ni `ThreadPoolTaskExecutor`.
- **La especificación vive en `design/concepts/*.md`**; el `package-info` solo la enlaza. Si cambias una acción,
  actualiza el `.md` y deja que `ConformidadDeEspecificacionesTest` lo verifique.
- **Migraciones** solo hacia adelante, en `db/migration/<módulo>/`, numeradas por módulo.

## Reglas de trabajo

- **ADR**: si hay que corregir una decisión, se corrige **en el mismo ADR, como si siempre hubiera dicho eso**, sin crear
  un ADR nuevo ni dejar notas de «modificado por». Una decisión realmente nueva sí puede tener su ADR.
- **Primero la prueba que falla**: antes de corregir un defecto o agregar una capacidad, escribe la prueba y comprueba
  que falla; después implementa.
- **Introduce fallas a propósito** en lo que agregues para confirmar que la prueba las detecta, y restaura el código
  después. No afirmes que algo está verificado si no corriste la prueba.
- **Versiones**: verifícalas en fuentes oficiales (Maven Central, `gh api repos/<org>/<repo>/releases/latest`, la
  documentación del proyecto) antes de fijarlas o afirmarlas. No las des de memoria.
- **La guía se regenera** después de cambiar código o ADR que ella cita (ver «Cómo regenerar la guía»). El código de los
  capítulos 9 a 12 y 14 se copia del proyecto con marcas `{{inc ruta | desde | hasta}}`; si cambias esas líneas, revisa que
  las marcas sigan encontrando su texto (`grep -c "{{inc" docs/fuente/guia.html` debe dar 0).
- **Fines de línea LF**. En Windows, al editar con Python usa `open(..., newline='')`, o el archivo queda con CRLF.
  `docs/gobernanza-ia/.gitattributes` fija LF también en el disco: con `core.autocrlf=true`, un `rebase` o un
  `checkout` los sacaba con CRLF y sus pruebas dejaban de reconocer el árbol.
- **Borrados en shell**: nunca `rm` con una variable sin proteger; usa `"${VAR:?}"/ruta`.
- **Respuestas técnicas**: acompáñalas con un diagrama de flujo y el nivel C4 que corresponda, en Mermaid.

## Ciclo de desarrollo seguro (ISO/IEC 27001:2022, control 8.25; ADR 0014)

1. **Diseño**: la decisión va en un ADR; si toca un concepto, también en su `design/concepts/*.md`. Los requisitos de
   seguridad se numeran en `docs/seguridad/aplicabilidad.md` (R1, R2…).
2. **Prueba que falla** antes del código. Si la prueba es evidencia de un control, su Javadoc menciona el número del
   control (`AplicabilidadTest` lo exige).
3. **Código** que cumpla `CodificacionSeguraTest` y pase SpotBugs con Find Security Bugs, sin excepciones.
4. **Sin secretos**: ninguna credencial, clave ni token en el repositorio. Las propiedades secretas van como
   `${VARIABLE}`, sin valor por omisión. Los datos de prueba se crean al correr.
5. **Migración nueva**: agrega su línea a `src/test/resources/migraciones.sha256`. Una publicada no se edita.
6. **PR** con la plantilla; ninguna puerta del CI en rojo.
7. Si cambias un control, una evidencia o un requisito, actualiza la declaración de aplicabilidad y el cap. 14 de la
   guía.

## Cómo validar

```bash
cd ejemplo-talleres
npm install --no-save --prefix /tmp/sync-engine @mit-sdg/sync-engine@1.2.0                          # Node 24
node /tmp/sync-engine/node_modules/@mit-sdg/sync-engine/dist/command/main.js check-design design/concepts/*.md
mvn verify                                                                                         # JDK 25 + Docker
docker run --rm -v "$PWD/target:/sbom:ro" ghcr.io/google/osv-scanner:v2.7.1 scan source -L /sbom/bom.json
```

Resultado esperado: `Design form check passed for 6 files.`, `Tests run: 97, Failures: 0, Errors: 0`,
`BugInstance size is 0` y `No issues found`.

- `npx @mit-sdg/sync-engine@1.2.0` falla sin Bun: su ejecutable declara `#!/usr/bin/env bun`. Córrelo con `node`.

- El JDK por defecto de la máquina del dueño es el 21: hace falta `JAVA_HOME` apuntando a un JDK 25.
- La suite tarda varios minutos (Testcontainers levanta PostgreSQL 18 por cada contexto). Usa un tiempo límite al
  correrla; una prueba que no falla sino que se cuelga es una señal (así se descubrió que hacía falta el límite de
  ocurrencias por flujo).

## Cómo regenerar la guía

```bash
python docs/fuente/construir.py <ruta>/mermaid.min.js      # genera docs/fuente/guia.html
# luego imprime a PDF con Chrome headless:
chrome --headless=new --allow-file-access-from-files --no-pdf-header-footer --virtual-time-budget=25000 \
  --print-to-pdf=docs/conceptos-en-el-diseno-de-software-guia.pdf file:///<ruta>/docs/fuente/guia.html
```

`mermaid.min.js` no está versionado (ver pendientes). Verifica después que el PDF no tenga texto `flowchart` (diagramas
sin dibujar) ni `{{inc`.

## Pendientes conocidos

1. **Proteger `main`** (controles 8.30 y 8.32: el repositorio no lo puede demostrar por sí solo). `docs/`,
   `ejemplo-talleres/` y `.github/` se publicaron en el PR #1 (12/12/2026) y el flujo `ejemplo-talleres` ya corrió
   en verde en GitHub, en el PR y en `main`. Falta la protección: al 15/12/2026 `main` no tiene protección de rama
   ni rulesets. Hay que exigir la revisión de CODEOWNERS y, como checks obligatorios, los tres trabajos del flujo:
   «Especificaciones (check-design de sync-engine)», «Pruebas y análisis estático (JDK 25, PostgreSQL 18 con
   Testcontainers)» y «Dependencias (OSV-Scanner sobre el SBOM)». Con una sola persona en el repositorio, exigir la
   aprobación de otra bloquea todos los PR: el autor no puede aprobar el suyo (probado en un repositorio temporal; ver
   `docs/gobernanza-ia/ESTADO.md`). Alternativa probada el 15/12/2026: dos rulesets, uno con los checks que nadie se
   salta y otro con la aprobación que el administrador se salta solo dentro de un PR, con cada salto registrado (ver
   «Con una sola persona» en la plantilla `proteger-rama.md` del árbol). Lo decide el dueño.
2. Hacer reproducible la construcción: fijar JDK 25 (Maven Toolchains o similar) y versionar Mermaid para la guía.
3. Retención de `motor.ocurrencia` (crece con cada acción; ADR 0007).
4. El monitor de publicaciones atascadas de Spring Modulith no tiene prueba automática (ADR 0005).
5. Registrar una falla usa una segunda conexión: bajo carga con muchas fallas podría agotar el pool (no probado).
6. Única pieza del modelo del paper sin implementar: reglas que reaccionan a una acción **pedida**, antes de ejecutarse
   (documentada como alternativa descartada en el ADR 0007).
7. Detalle de la guía: la página 30 queda con poco texto por un salto de página.
