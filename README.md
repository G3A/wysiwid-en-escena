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

## Relacionados

- [G3A/legible-software-escenarios](https://github.com/G3A/legible-software-escenarios): los escenarios del artículo, ejecutables y con pruebas.
- [G3A/arp-en-escena](https://github.com/G3A/arp-en-escena): la guía equivalente sobre ARP.

## Verlo en local

Es un único archivo HTML sin compilación: abre `index.html` en el navegador. Las fuentes tipográficas se cargan desde Google Fonts.
