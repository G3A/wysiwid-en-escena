# 0014 · El desarrollo seguro se declara control por control, y cada control tiene su evidencia

**Estado:** aceptada · 2026-12-11

## Contexto

La norma ISO/IEC 27001:2022 agrupa en su Anexo A diez controles que tocan el ciclo de vida del software: del **8.25**
(ciclo de desarrollo seguro) al **8.34** (protección de los sistemas durante pruebas de auditoría). La norma certifica
el sistema de gestión de una organización, no un programa. Lo que sí le toca a un repositorio es dejar **evidencia
verificable** de cómo cumple cada control que le aplica.

Un documento que dice «cumplimos» envejece en cuanto alguien cambia el código. Este ejemplo ya tenía una costumbre
mejor: cada ADR nombra la prueba que lo verifica. Esta decisión extiende esa costumbre a los controles de seguridad.

Nota de derechos: la norma es un documento con derechos de autor. Aquí se citan solo el número y un título breve de
cada control, con palabras propias; su texto no se reproduce.

## Decisión

1. **Declaración de aplicabilidad**: [`docs/seguridad/aplicabilidad.md`](../seguridad/aplicabilidad.md) tiene una fila
   por control, del 8.25 al 8.34, con cuatro datos: si aplica (`Sí`, `Parcial` o `No`), cómo se cumple, los ADR que lo
   deciden y la evidencia (pruebas y archivos del repositorio). Un control que no aplica dice por qué.
2. **La declaración se verifica en cada build** (`AplicabilidadTest`): están los diez controles; cada ADR y cada
   evidencia nombrados existen; y cada prueba nombrada **menciona el número de su control**. La traza va en los dos
   sentidos: de la declaración a la prueba y de la prueba al control.
3. **El ciclo** (control 8.25) es el que ya seguía el ejemplo, con dos puertas nuevas:
   1. **Diseño**: el cambio se decide en un ADR y, si toca un concepto, en su especificación de `design/concepts/`.
      Los requisitos de seguridad (8.26) se escriben ahí, en la declaración, como requisitos numerados.
   2. **Prueba que falla**: antes de corregir o agregar algo se escribe la prueba y se la ve fallar.
   3. **Código** que cumple el estándar de codificación (8.28), verificado por `CodificacionSeguraTest`.
   4. **Pull request** a `main`, con la plantilla `.github/pull_request_template.md` y revisión de quien figura en
      `.github/CODEOWNERS` (8.30 y 8.32).
   5. **Puertas del CI** (8.29), todas obligatorias: `check-design`, `mvn verify` (pruebas, análisis estático) y la
      revisión de dependencias del SBOM (ADR 0016).
4. **Gestión de cambios** (8.32): además del PR, las migraciones publicadas no se editan
   (`MigracionesInmutablesTest`, ADR 0010).
5. **Ambientes** (8.31): ninguna credencial vive en el repositorio ni tiene valor por omisión; cada ambiente trae las
   suyas por variables de entorno (`SinSecretosEnElRepositorioTest`).
6. **Información de prueba** (8.33): las pruebas crean sus datos al correr, sobre una base vacía en un contenedor; no
   hay copias de datos reales (`DatosDePruebaSinteticosTest`).

## Alternativas descartadas

- **Un documento de cumplimiento aparte, sin pruebas**: es lo habitual y es lo que envejece. Nadie se entera cuando
  deja de ser cierto.
- **Cubrir todo el Anexo A**: la mayoría de sus controles son de la organización (personas, proveedores, instalaciones)
  y no tienen evidencia posible en un repositorio. Se cubre el bloque del ciclo de desarrollo, que sí la tiene.
- **Herramientas comerciales de cumplimiento**: agregan una plataforma para algo que el build ya puede comprobar.

## Consecuencias

- La declaración no puede quedar desactualizada sin que falle el build.
- Agregar un control o una evidencia cuesta una fila y, si hace falta, una prueba que mencione el control.
- Lo que el repositorio no puede demostrar queda dicho como tal: la protección de la rama `main` es una configuración
  de GitHub (8.30 y 8.32) y el ejemplo no tiene ambientes productivos (8.31 y 8.34).

## Verificación

`AplicabilidadTest`. Cada control declarado nombra sus propias pruebas en la declaración.
