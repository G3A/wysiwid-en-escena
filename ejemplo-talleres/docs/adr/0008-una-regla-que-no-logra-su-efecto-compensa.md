# 0008 · Si una promoción no logra el lugar, otra regla compensa con la acción inversa

**Estado:** aceptada · 2026-12-11

## Contexto

Cuando se libera un lugar, el primero de la fila debe tomarlo. Pero entre la liberación y las reglas hay un intervalo
(ADR 0005): si otra persona toma ese lugar antes, la toma de quien esperaba falla con `Agotado`, y esa persona ya salió
de la fila. Si nada lo corrige, pierde su puesto sin haber hecho nada.

## Decisión

Tres reglas, **una decisión cada una**:

1. `PromoverDesdeEspera` — **cuando** `Cupo.liberar(r)` → `Liberado`, **entonces** `ListaDeEspera.extraerPrimero(r)`.
2. `TomarAlPromovido` — **cuando** `Cupo.liberar(r)` → `Liberado` y `ListaDeEspera.extraerPrimero(r)` →
   `Extraido(s)`, **entonces** `Cupo.tomar(r, s)`.
3. `RestituirSiNoSePromovio` — **cuando** `ListaDeEspera.extraerPrimero(r)` → `Extraido(s, orden)` y `Cupo.tomar(r, s)`
   → `Agotado`, **entonces** `ListaDeEspera.restituir(r, s, orden)`: la **acción inversa** de `extraerPrimero`, que
   devuelve a la persona a su puesto. Por eso `extraerPrimero` devuelve el puesto y el orden admite un valor explícito
   (migración `espera/V2__restituir.sql`).

Y `EsperarSiAgotado` exige en su «cuando» que el flujo empiece con `Web.recibir` en `/inscripciones`: solo anota a quien
**pidió** lugar. Una toma fallida dentro de una promoción no la anota; la compensa la regla 3.

### Origen de la idea

La compensación **no viene de *The Essence of Software***, que no trata transacciones ni fallas parciales. Del libro sí
viene que un concepto ofrezca **acciones que deshacen otras** como parte de su comportamiento; `restituir` es eso.
Usarla para compensar un paso posterior que falló viene de las *sagas* (Hector Garcia-Molina y Kenneth Salem, «Sagas»,
SIGMOD 1987). Que la compensación sea **una regla aparte**, y no un `if` dentro de otra, es lo que pide el patrón de
sincronizaciones.

## Alternativas descartadas

- **Revertir el disparo**: esconde la corrección en la infraestructura y deja de funcionar si un concepto se muda a otra
  base.
- **Reservar el lugar liberado para la fila dentro de Cupo**: elimina el intervalo, pero Cupo tendría que saber que existe
  una lista de espera.
- **Unir Cupo y ListaDeEspera en un solo concepto**: daría atomicidad, pero mezclaría dos propósitos.

## Consecuencias

- Toda acción que una regla pueda tener que deshacer necesita su inversa en el concepto dueño.
- **Intervalo de equidad declarado**: alguien que llega por HTTP puede tomar un lugar recién liberado antes de que las
  reglas corran. Quien esperaba no pierde su puesto y será el próximo.

## Verificación

`CompensacionEIdempotenciaTest.carrera_elPrimeroEnEsperaConservaSuPuesto`: fuerza la carrera, comprueba que Beto
conserva su puesto, que corrió `RestituirSiNoSePromovio` y que no corrió `EsperarSiAgotado`. Sin la regla 3, la prueba
falla. `ListaDeEsperaPrincipioOperacionalTest.restituirDevuelveAlSolicitanteASuPuestoOriginal` prueba la inversa.
