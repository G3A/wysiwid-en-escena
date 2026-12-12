# 0009 · Capacidad y orden se deciden dentro de la acción dueña del estado

**Estado:** aceptada · 2026-12-11

## Contexto

«Nunca más personas que lugares» y «se atiende en orden de llegada» son decisiones que no pueden depender del momento en
que se observan. Una regla que primero consulta los lugares libres y después toma uno puede ser adelantada por otra
solicitud entre las dos operaciones.

## Decisión

1. La capacidad se decide dentro de `Cupos.tomar`, **bajo un bloqueo de fila del recurso**
   (`EntityManager.find(…, PESSIMISTIC_WRITE)`, que genera `SELECT … FOR UPDATE`). Mientras una toma tiene el bloqueo, las
   demás del mismo recurso esperan; cuando entran, ven lo que la anterior confirmó.
2. `liberar` y `definir` toman el mismo bloqueo, así que ninguna acción sobre un recurso se mezcla con otra.
3. El invariante también está en la base: `CHECK (ocupados BETWEEN 0 AND capacidad)`.
4. El orden de la fila se decide dentro de `ListaDeEspera.extraerPrimero`: el primero por `orden`, bloqueado con
   `PESSIMISTIC_WRITE` y *timeout* `-2`, que Hibernate traduce a `FOR NO KEY UPDATE SKIP LOCKED`. Dos extracciones
   simultáneas nunca sacan a la misma persona.
5. Las reglas **no consultan para decidir** capacidad ni orden: piden la acción y otras reglas reaccionan a su resultado
   (ADR 0004). El «donde» de una regla es una observación del momento, no una garantía.

## Alternativas descartadas

- **Consultar `disponibles` en la regla y después tomar**: condición de carrera.
- **Bloqueo optimista (`@Version`)**: correcto, pero bajo una demanda alta sobre el mismo recurso casi todas las tomas
  fallarían y habría que reintentarlas. El bloqueo pesimista las ordena sin reintentos.
- **Una sola sentencia SQL** (`UPDATE … WHERE ocupados < capacidad RETURNING …`): atómica y sin bloqueo explícito, pero
  fuera de JPA (ADR 0012).
- **Bloqueos en Java** (`synchronized`, locks por recurso): no funcionan con más de una instancia de la aplicación.

## Consecuencias

- La corrección de la capacidad no depende de cuántas instancias de la aplicación haya: la garantiza la base.
- Las tomas de **un mismo** recurso se serializan; las de recursos distintos corren en paralelo.

## Verificación

`CupoConcurrenciaTest`: 50 tomas simultáneas (hilos virtuales) sobre 10 lugares; entran exactamente 10. Sin el bloqueo
pesimista, la misma prueba deja entrar a las 50.
