# ejemplo-talleres

Ejemplo validado de la guía [Conceptos en el diseño de software](../docs/conceptos-en-el-diseno-de-software-guia.pdf):
conceptos independientes (Catalogo, Cupo, ListaDeEspera, Recordatorio, Web, Permiso), un motor que registra cada acción con su
flujo y 26 sincronizaciones declarativas «cuando … donde … entonces …» (escrituras y lecturas), sobre
**Java 25 · Spring Boot 4.2.0 · Spring Modulith 2.2.0 · PostgreSQL 18**.

## Decisiones de arquitectura

Las dieciséis decisiones del ejemplo, cada una con la prueba que la verifica, están en [`docs/adr/`](docs/adr/README.md).

## Especificaciones

Cada concepto tiene su especificación en [`design/concepts/`](design/concepts), con el formato de
[sync-engine](https://github.com/mit-sdg/sync-engine) (ADR 0003). Para validar su forma (Node 24):

```bash
npm install --no-save --prefix /tmp/sync-engine @mit-sdg/sync-engine@1.2.0
node /tmp/sync-engine/node_modules/@mit-sdg/sync-engine/dist/command/main.js check-design design/concepts/*.md
```

El ejecutable de sync-engine 1.2.0 declara `#!/usr/bin/env bun`: con `npx` falla si no hay Bun instalado, y con
`node` funciona.

Que cada especificación coincida con su clase lo comprueba `ConformidadDeEspecificacionesTest`, dentro de `mvn verify`.

## Ejecutar las pruebas

Requisitos: JDK 25 y Docker en ejecución (Testcontainers levanta `postgres:18`).

```bash
mvn verify
```

`mvn verify` corre también el análisis estático de seguridad (SpotBugs con Find Security Bugs) y deja la lista de
materiales en `target/bom.json`. Para revisar sus dependencias como lo hace el CI:

```bash
docker run --rm -v "$PWD/target:/sbom:ro" ghcr.io/google/osv-scanner:v2.7.1 scan source -L /sbom/bom.json
```

En GitHub, [`.github/workflows/ejemplo-talleres.yml`](../.github/workflows/ejemplo-talleres.yml) corre los tres pasos.

Resultado esperado: `Tests run: 97, Failures: 0, Errors: 0, Skipped: 0`, `BugInstance size is 0` y
`No issues found`.

## Desarrollo seguro (ISO/IEC 27001:2022, controles 8.25 a 8.34)

La [declaración de aplicabilidad](docs/seguridad/aplicabilidad.md) dice, control por control, si aplica, cómo se cumple,
qué ADR lo decide y qué prueba lo demuestra. `AplicabilidadTest` la verifica en cada build.

Para correr la aplicación fuera de las pruebas hacen falta `DB_PASSWORD` y `TALLERES_IDENTIDAD_CLAVE_HMAC` (Base64,
256 bits o más), y opcionalmente `TALLERES_ADMINISTRADOR_INICIAL`. No tienen valor por omisión (ADR 0015).
La documentación de módulos (PlantUML C4) queda en `target/spring-modulith-docs`.

## Regenerar la guía

El código de los capítulos 9 a 12 y 14 de la guía se copia de este proyecto al generarla:

```bash
python ../docs/fuente/construir.py <ruta-a>/mermaid.min.js
# luego imprimir docs/fuente/guia.html a PDF (Chrome headless --print-to-pdf)
```
