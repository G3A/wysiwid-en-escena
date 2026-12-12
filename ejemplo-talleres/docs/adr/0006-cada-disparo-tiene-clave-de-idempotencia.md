# 0006 · Cada disparo tiene una clave de idempotencia en la misma transacción que su efecto

**Estado:** aceptada · 2026-12-11

## Contexto

Con entrega al menos una vez (ADR 0005), el motor puede evaluar la misma ocurrencia dos veces, incluso al mismo tiempo.
Algunas acciones toleran la repetición por sí solas (`tomar` devuelve `Tomado` con `nueva` en falso, `anotar` ignora a quien ya está),
pero **`extraerPrimero` no**: cada llamada saca a otra persona. Una liberación evaluada dos veces promovería a dos
personas.

## Decisión

1. La **clave de un disparo** es el nombre de la regla más las ocurrencias que cumplieron su «cuando» (ordenadas), y el
   número de marco si el «donde» produjo más de uno.
2. Antes de pedir las acciones del «entonces», el motor inserta la clave en `motor.disparo` con
   `ON CONFLICT DO NOTHING` (SQL nativo, porque JPA no tiene «insertar si no existe»). Solo si la insertó pide las
   acciones.
3. La clave y las acciones se escriben **en la misma transacción**: si una acción falla, la clave se revierte con ella y
   la reentrega vuelve a intentar; si se confirmaron, la reentrega no hace nada.
4. Ante dos evaluaciones simultáneas, la clave primaria las serializa: la segunda espera a la primera y luego no inserta.
5. Cada ocurrencia pedida por una regla guarda la clave de su disparo: la procedencia queda completa (ADR 0007).

## Alternativas descartadas

- **Hacer idempotente cada acción por separado**: no siempre es posible sin cambiar su significado (`extraerPrimero`), y
  deja la garantía repartida en cada concepto.
- **Confiar en que la reentrega es rara**: sin la clave, cada evaluación repetida vuelve a disparar las reglas, y el
  flujo crece hasta el presupuesto del ADR 0005.

## Consecuencias

- La garantía depende de que la clave y las acciones compartan base y transacción. Si un concepto se mudara a otra base,
  habría que revisar esta decisión.

## Verificación

`CompensacionEIdempotenciaTest`:
- `reentrega_unaLiberacionPromueveAUnaSolaPersona` y `reentregaConcurrente_disparaExactamenteUnaVez`;
- con la clave desactivada, las tres pruebas fallan: el flujo supera el presupuesto.
