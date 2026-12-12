# 0016 · El build analiza el código y las dependencias, y se detiene ante un hallazgo

**Estado:** aceptada · 2026-12-11

## Contexto

Las pruebas verifican lo que alguien pensó en probar. Los controles 8.28 (codificación segura) y 8.29 (pruebas de
seguridad) de ISO/IEC 27001:2022 piden además buscar lo que nadie pensó: patrones de código inseguro y dependencias con
vulnerabilidades conocidas. Ese análisis sirve si **detiene** el cambio; un informe que nadie lee no es una puerta.

## Decisión

1. **Análisis estático en `mvn verify`**: SpotBugs 4.10.5 con el complemento Find Security Bugs 1.14.0. Mira solo las
   categorías `SECURITY` y `MALICIOUS_CODE` (`src/spotbugs/seguridad.xml`) de prioridad media o alta, y **falla el
   build** con cualquier hallazgo. Corre igual en local y en el CI.
2. **Lista de materiales (SBOM)**: en la fase `package`, el plugin CycloneDX 2.9.3 genera `target/bom.json` con las
   dependencias de ejecución ya resueltas (las versiones que hereda del BOM de Spring Boot incluidas).
3. **Análisis de dependencias en el CI**: el job `dependencias` revisa ese SBOM con OSV-Scanner 2.7.1 (imagen
   `ghcr.io/google/osv-scanner:v2.7.1`) contra osv.dev. **Cualquier vulnerabilidad conocida detiene el build.** Una
   excepción se registra en un `osv-scanner.toml` con su motivo y una fecha de vencimiento, y pasa por PR como cualquier
   otro cambio.
4. **Actualizaciones**: Dependabot propone cada semana las versiones nuevas de Maven y de las acciones de GitHub
   (`.github/dependabot.yml`). Cada propuesta pasa por las mismas puertas.

## Alternativas descartadas

- **OWASP Dependency-Check**: necesita descargar la base del NVD, con una clave de API, en cada corrida.
- **Pasarle el `pom.xml` a OSV-Scanner**: lo intentamos y descartó las 16 dependencias, porque no resuelve las
  versiones que vienen del BOM. El SBOM ya trae las 98 resueltas.
- **CodeQL**: es una buena opción en GitHub, pero no corre en local igual que en el CI. Con SpotBugs, el desarrollador
  ve el hallazgo antes de subir el cambio.
- **Informar sin bloquear**: un hallazgo que no detiene el build se acumula.

## Consecuencias

- El primer análisis encontró 6 hallazgos reales de exposición de estado mutable (`EI_EXPOSE_REP`) en `Registro` y
  `Respuesta`. Se corrigieron con copias de solo lectura en el constructor del record.
- El SBOM queda como artefacto del CI: es el inventario de lo que se entrega.
- Una vulnerabilidad nueva en una dependencia puede detener un build sin que el código haya cambiado. Así debe ser.

## Verificación

- `mvn verify` corre el análisis estático y falla con un hallazgo. Antes de las correcciones fallaba con los 6 hallazgos
  descritos arriba.
- La puerta de dependencias se probó con una falla a propósito: a una copia del SBOM se le agregó
  `log4j-core 2.14.1`, y OSV-Scanner reportó 8 vulnerabilidades (entre ellas `GHSA-jfh8-c2jp-5v3q`, CVSS 10.0) y salió
  con código 1. Con el SBOM real: 98 paquetes, ninguna vulnerabilidad.
- `AplicabilidadTest` comprueba que los archivos de configuración nombrados en la declaración existen.
