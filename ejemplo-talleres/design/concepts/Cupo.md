# Cupo

## Purpose

Repartir una capacidad limitada entre quienes la piden, sin excederla nunca.

## Principle

Si se define la capacidad de un recurso en n, las primeras n personas distintas que lo toman consiguen lugar y la
siguiente es rechazada porque no queda lugar. Cuando alguien libera su lugar, una nueva toma vuelve a tener éxito.

## Types

```types
external Recurso
  Lo que se reparte; para el concepto es un identificador opaco (aquí, un taller).

external Solicitante
  Quien pide un lugar; también un identificador opaco.
```

## State

```state
a set of Recursos with
  a capacidad Number
  an asignados set of Solicitante
  Rule: la cantidad de asignados de un recurso nunca supera su capacidad.
```

## Actions

```actions
definir(recurso: Recurso, capacidad: Number) : returns (capacidad: Number)
  where capacidad no es menor que la cantidad de asignados de recurso
  then
    fija la capacidad de recurso en capacidad
    returns capacidad
  where capacidad es menor que la cantidad de asignados de recurso
  then
    refuses POR_DEBAJO_DE_ASIGNADOS "La capacidad no puede quedar por debajo de los lugares ya asignados."

tomar(recurso: Recurso, solicitante: Solicitante) : returns (ocupados: Number, nueva: Flag)
  where recurso no tiene capacidad definida
  then
    refuses NO_EXISTE "El recurso no tiene capacidad definida."
  where solicitante ya está en los asignados de recurso
  then
    no cambia nada; nueva es falso
    returns ocupados, nueva
  where la cantidad de asignados de recurso es menor que su capacidad
  then
    agrega solicitante a los asignados de recurso; nueva es verdadero
    returns ocupados, nueva
  where la cantidad de asignados de recurso es igual a su capacidad
  then
    refuses AGOTADO "No quedan lugares."

liberar(recurso: Recurso, solicitante: Solicitante) : returns ()
  where solicitante está en los asignados de recurso
  then
    quita solicitante de los asignados de recurso
    returns
  where solicitante no está en los asignados de recurso
  then
    refuses NO_ASIGNADO "El solicitante no tenía lugar."
```

## Queries

```queries
_disponibles(recurso: Recurso) : optional (disponibles: Number)
  La capacidad menos la cantidad de asignados. Sin fila si el recurso no tiene capacidad definida.

_asignado(recurso: Recurso, solicitante: Solicitante) : one (asignado: Flag)
  Si solicitante está entre los asignados de recurso; falso si el recurso no existe.
```
