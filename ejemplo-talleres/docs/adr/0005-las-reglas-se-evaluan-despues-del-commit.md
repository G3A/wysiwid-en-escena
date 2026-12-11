# 0005 · Las sincronizaciones son reglas declarativas que ejecuta un motor, después del commit

**Estado:** aceptada · 2026-12-11

## Contexto

En el patrón de conceptos y sincronizaciones, la composición se escribe como **reglas**: «cuando» ocurren ciertas
acciones en un mismo flujo, «donde» el estado de los conceptos cumple ciertas condiciones, «entonces» se piden otras
acciones. Las reglas son datos que un motor ejecuta, no código que llama a los conceptos. Eso es lo que permite leerlas,
validarlas y razonar sobre ellas de una sola vez.

## Decisión

1. **Cada regla es un valor `Sincronizacion`**, escrito con un vocabulario mínimo (`accion`, `consulta`, `invocar`,
   `v`) y declarado como bean en el módulo `sincronizaciones`:
   - **cuando**: uno o más patrones de acción (concepto, acción, entrada y salida) que deben ocurrir **en el mismo
     flujo**; la misma variable en dos patrones exige el mismo valor;
   - **donde**: consultas a conceptos y cálculos que ligan más variables; cada fila de una consulta produce un marco.
     `sinFilas(consulta)` deja seguir solo si la consulta no devuelve nada (la negación). `reunir(variable, forma)`
     junta todos los marcos en uno solo, con `variable` = la lista de la forma resuelta en cada marco, en orden: así
     una consulta de muchas filas produce una sola respuesta (el equivalente a los *formers* de sync-engine);
   - **entonces**: acciones a pedir, con argumentos que son valores o variables.
2. **El motor** (módulo `motor`) ejecuta cada acción, la **registra como ocurrencia** en la misma transacción que el
   cambio de estado del concepto y publica `CompletacionRegistrada`.
3. **La evaluación ocurre después del commit**, de forma asíncrona: el evento se guarda en el registro de publicaciones
   de Spring Modulith en la misma transacción que la acción, así que no se pierde si la aplicación se cae. La entrega es
   **al menos una vez** (ADR 0006).
   - **Spring Modulith no reenvía solo.** Si la evaluación lanza una excepción, la publicación queda `FAILED`; la tarea
     `Reenvio` del motor la reenvía cada `talleres.motor.reenvio.intervalo` (30 s), solo si falló hace al menos
     `talleres.motor.reenvio.edad-minima` (30 s).
   - **Publicaciones atascadas por una caída**: el monitor de Spring Modulith marca `FAILED` las que siguen publicadas
     sin tomar después de 2 minutos o tomadas sin terminar después de 5 (`spring.modulith.events.staleness.*`), y así
     también se reenvían.
   - **Abandono**: después de 5 intentos (`spring.modulith.events.resubmission.abandon-after-attempts`), la publicación
     queda `ABANDONED` y no se reintenta más. Una falla que no es pasajera (por ejemplo, un `CHECK`) no se reintenta para
     siempre; queda a la vista en el registro del motor (ADR 0007).
4. **Cada disparo corre en su propia transacción.** Las acciones del «entonces» de un mismo disparo comparten esa
   transacción.
5. **El motor valida las reglas al arrancar**: conceptos, acciones, consultas, parámetros y variables ligadas. Una regla
   inválida impide que la aplicación arranque.
6. **Una acción que falla no dispara reglas.** Queda registrada como `fallida` (ADR 0007); si la pidió una regla, el
   disparo se revierte entero y Spring Modulith conserva el evento sin completar; si el flujo empezó con un pedido HTTP,
   el pedido recibe 500.
7. **Presupuesto por flujo**: si un flujo supera 500 ocurrencias (`talleres.motor.maximo-ocurrencias-por-flujo`), el motor
   deja de evaluarlo y falla con un error explícito. El motor no detecta ciclos entre reglas; el presupuesto los corta.

## Alternativas descartadas

- **Listeners Java imperativos** (`@ApplicationModuleListener` en cada regla): se leen bien, pero cada regla es código que
  llama a los conceptos. No se pueden listar, validar ni analizar como reglas, y una regla tiende a encadenar varias
  decisiones con `if` y `switch`.
- **Reglas en YAML interpretadas**: separarían las reglas del compilador. El vocabulario en Java las mantiene
  declarativas y, a la vez, revisadas por el compilador y por el motor al arrancar.
- **Evaluación síncrona dentro de la transacción de la acción**: la falla de una regla revertiría la acción de otro
  concepto.
- **Reenviar al reiniciar** (`spring.modulith.events.republish-outstanding-events-on-restart`): con varias instancias,
  una que arranca reenviaría lo que otra todavía está evaluando; la propia documentación de Spring Modulith lo desaconseja.
  El monitor de atascadas cubre el mismo caso sin ese riesgo.

## Consecuencias

- La composición completa se lee en cuatro archivos de reglas, sin seguir llamadas entre clases.
- Entre una acción y la regla que reacciona hay un intervalo; el ADR 0008 trata lo que puede pasar en él.
- Las pruebas de reglas esperan los efectos, o apagan la evaluación automática
  (`talleres.motor.evaluacion-automatica=false`) para decidir cuándo evalúa el motor.

## Verificación

- `SincronizacionesTest`: las reglas sobre flujos reales, y las 26 reglas con nombres únicos.
- `LecturasTest`: `reunir` (muchas filas, una respuesta; lista vacía sin filas) y `sinFilas` (404).
- `CompensacionEIdempotenciaTest`: evaluación controlada.
- `ReenvioTest`: una regla que falla la primera vez termina completándose por el reenvío; sin `Reenvio`, la prueba no
  pasa. El monitor de atascadas no tiene prueba automática: depende de simular una caída del proceso, y se confía en la
  configuración documentada de Spring Modulith.
- `EstructuraDelCodigoTest.lasSincronizacionesSonDeclarativas`: el módulo de reglas no llama a ningún concepto.
- `EstructuraDelCodigoTest.soloElMotorEscuchaEventos`.
