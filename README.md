# WYSIWID en escena

Guía interactiva del patrón de **conceptos y sincronizaciones** del artículo
*What You See Is What It Does: A Structural Pattern for Legible Software* (Eagon Meng y Daniel Jackson, Onward! 2025):
dos role plays y un homenaje a sus autores.

**Ver la página:** https://g3a.github.io/wysiwid-en-escena/

> **No es material oficial.** Lo escribió un lector del artículo y del código, no los autores.
> Fuentes originales: [el artículo](https://arxiv.org/abs/2508.14511) ·
> [el resumen de Daniel Jackson](https://essenceofsoftware.com/posts/wysiwid/) ·
> [eagonmeng/sync-blank](https://github.com/eagonmeng/sync-blank) ·
> [mit-sdg/sync-engine](https://github.com/mit-sdg/sync-engine)

## Qué contiene

La página tiene un selector arriba con tres entradas:

| Entrada | De qué trata |
|---|---|
| **Obra 1 · Un requisito de negocio (conceptos + syncs)** | Una semana de trabajo resolviendo un problema de moderación en Conduit, el blog de ejemplo del artículo. Cada escena muestra quién hace qué, la herramienta, el código de conceptos y sincronizaciones, y las decisiones explícitas e implícitas. Incluye un asistente LLM, como en el artículo. |
| **Obra 2 · La arquitectura en C4** | Un arquitecto explica el patrón con diagramas C4: contexto, contenedores, conceptos, sincronizaciones, el motor por dentro, flujos y procedencia, el papel del LLM, la evolución del código, calidad, una comparación con ARP y qué repositorio seguir. |
| **Blog · Homenaje a los autores** | El libro *The Essence of Software* resumido, la idea del artículo, lo que más se admira del trabajo y cómo evolucionó hasta el código actual. |

## Qué es verificado y qué es ilustrativo

- **Verificado:** las convenciones de conceptos y sincronizaciones, `Frames.query`, `synced`, las rutas de paso directo de la plantilla del curso, las licencias y las fechas de cada repositorio, la ficha del libro y la cita de Jackson.
- **Ilustrativo:** el caso CND-17, el código de las sincronizaciones (escrito en el estilo del motor), las herramientas del equipo y las cifras. Cada pieza ilustrativa está marcada en la página.
- **Homenaje:** las valoraciones son del lector; las ideas se citan del artículo y del blog de Jackson.

## Atribuciones

- Los fragmentos de código de `eagonmeng/sync-blank` que aparecen en la página son © MIT CSAIL, licencia Apache-2.0.
- La cita de Daniel Jackson proviene de su [entrevista con Princeton University Press](https://press.princeton.edu/ideas/daniel-jackson-on-the-essence-of-software).

## Guía de estudio y ejemplo validado

- **[Conceptos en el diseño de software](docs/conceptos-en-el-diseno-de-software-guia.pdf)** (PDF): guía de estudio
  que aplica a Java 25 las ideas de *The Essence of Software*. Es material original: resume con
  palabras propias y cita las fuentes; no traduce el libro. Su fuente está en [`docs/fuente/`](docs/fuente) e incrusta
  el código real del ejemplo.
- **[`ejemplo-talleres/`](ejemplo-talleres/README.md)**: el ejemplo de la guía, con conceptos independientes, un motor
  que registra cada acción y sincronizaciones declarativas «cuando … donde … entonces …», sobre Java 25, Spring Boot
  4.2.0, Spring Modulith 2.2.0 y PostgreSQL 18. Trae sus 16 decisiones de arquitectura, cada una con la prueba que la
  verifica, y la evidencia de desarrollo seguro de ISO/IEC 27001:2022 (controles 8.25 a 8.34). El flujo
  `ejemplo-talleres` lo valida cada vez que cambia.

## Gobernanza de la IA (`docs/gobernanza-ia/`)

Material aparte, sobre otro tema: decidir qué normas de IA te aplican, implementarlas con evidencia y dejarlas listas
para una auditoría. Son tres páginas HTML que se abren en el navegador, sin servidor ni compilación:

| Página | Qué hace |
|---|---|
| [`arbol-de-decision.html`](docs/gobernanza-ia/arbol-de-decision.html) | 13 preguntas llevan a las normas que te alcanzan (Reglamento de IA de la UE, RGPD, leyes de seis países de América, ISO/IEC 27001 y 42001, NIST AI RMF) y cada norma a un plan con tareas, evidencias con vencimiento y plantillas. Descarga un paquete de cumplimiento para tu repositorio: registro de evidencias, verificador en Python y flujos de GitHub Actions. |
| [`visor-auditoria.html`](docs/gobernanza-ia/visor-auditoria.html) | Visor de solo lectura para el auditor: abre el expediente que genera el CI y lo revisa control por control, con las huellas SHA-256 comprobadas y notas exportables. No usa la red. |
| [`recorrido.html`](docs/gobernanza-ia/recorrido.html) | Recorrido de 32 pasos, con capturas y salidas reales de terminal, desde las primeras respuestas hasta la auditoría. |

Las referencias legales se verificaron en fuentes oficiales en diciembre de 2026; orientan y no reemplazan la revisión
de un abogado. Pruebas: `python -m unittest discover -s docs/gobernanza-ia/pruebas` (requiere Node; las del
navegador usan Chrome o Firefox si están instalados).

## Relacionados

- [G3A/legible-software-escenarios](https://github.com/G3A/legible-software-escenarios): los escenarios del artículo, ejecutables y con pruebas.
- [G3A/arp-en-escena](https://github.com/G3A/arp-en-escena): la guía equivalente sobre ARP.

## Verlo en local

Es un único archivo HTML sin compilación: abre `index.html` en el navegador. Las fuentes tipográficas se cargan desde Google Fonts.
