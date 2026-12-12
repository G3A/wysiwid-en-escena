# 0004 · Los resultados de negocio son valores: un caso de éxito y un caso sin datos por cada rechazo

**Estado:** aceptada · 2026-12-11

## Contexto

«No hay lugar» o «el solicitante no tenía lugar» no son errores del programa: son desenlaces previstos de una acción, y
las reglas tienen que poder reaccionar a cada uno. Si viajan como excepciones, el motor no puede registrarlos como lo
que ocurrió y ninguna regla puede escucharlos. Además, la especificación (ADR 0003) distingue el resultado de una acción
de sus rechazos, y el código tiene que poder compararse con ella.

## Decisión

1. Una acción **sin rechazos** devuelve `void` o un `record` con los campos de su resultado (`Publicado(oferta)`,
   `Recibida(solicitud)`).
2. Una acción **con rechazos** devuelve un **tipo sellado** con:
   - **un único caso de éxito**, con los mismos campos en todas sus ramas: `Tomado(ocupados, nueva)` cubre tanto la
     toma nueva como la repetida (`nueva` es falso);
   - **un caso sin campos por cada rechazo**, con el código de la especificación en MAYÚSCULAS_CON_GUIONES: `Agotado` es
     `AGOTADO`, `NoExiste` es `NO_EXISTE`, `PorDebajoDeAsignados` es `POR_DEBAJO_DE_ASIGNADOS`.
3. Un rechazo **no lleva datos**. Si una regla necesita un dato para responder, lo pide con una consulta en su «donde».
4. El motor registra la salida como un mapa: **`resultado`** es el nombre del caso, y los demás campos son los
   componentes del `record` (por ejemplo, `{resultado: "Tomado", ocupados: 1, nueva: true}` o
   `{resultado: "Agotado"}`). Una regla escucha un desenlace con `.salida("resultado", "Agotado")`.
5. Una consulta que no encuentra lo pedido devuelve `Optional.empty()`, no una excepción (`Cupos.disponibles`).
6. Las excepciones quedan para **defectos** (por ejemplo, una capacidad negativa) y fallas técnicas. Un defecto en una
   regla hace fallar su disparo, que queda registrado y se reintenta (ADR 0005 y 0007).

## Alternativas descartadas

- **Excepciones de negocio**: no quedarían registradas como desenlace, y ninguna regla podría reaccionar a ellas.
- **Varios casos de éxito con campos distintos** (`Tomado(ocupados)` y `YaAsignado()`): la especificación no puede
  expresarlo, porque todas las ramas exitosas de una acción devuelven los mismos campos.
- **Rechazos con datos** (`Agotado(capacidad)`): cómodos para la respuesta HTTP, pero la especificación no los puede
  declarar; el dato se obtiene con una consulta.

## Consecuencias

- Cada desenlace es visible en el registro del motor y puede tener su propia regla (por ejemplo, 201, 204, 409 y 404
  para `tomar`).
- La respuesta 409 de una inscripción ya no informa la capacidad: si hiciera falta, la regla la consultaría.

## Verificación

`ConformidadDeEspecificacionesTest` (forma de cada resultado frente a la especificación), las pruebas de cada concepto
y las de reglas, que escuchan desenlaces (`SincronizacionesTest`).
