# ListaDeEspera

## Purpose

Atender en orden de llegada a quienes no consiguieron lo que pedían.

## Principle

Si una persona se anota antes que otra en la espera de un recurso, al extraer al primero sale ella y después la otra.
Si a quien salió se lo restituye, vuelve a su puesto original, delante de quienes se anotaron después.

## Types

```types
external Recurso
  Aquello por lo que se espera; un identificador opaco.

external Solicitante
  Quien espera; un identificador opaco.
```

## State

```state
a set of Inscripciones with
  a recurso Recurso
  a solicitante Solicitante
  an orden Number
  unique recurso and solicitante
  Rule: el orden crece con cada anotación; restituir conserva el orden original.
```

## Actions

```actions
anotar(recurso: Recurso, solicitante: Solicitante) : returns ()
  where solicitante no está en la espera de recurso
  then
    agrega una inscripción con el siguiente orden de llegada
    returns
  where solicitante ya está en la espera de recurso
  then
    no cambia nada; conserva su puesto
    returns

retirar(recurso: Recurso, solicitante: Solicitante) : returns ()
  where true
  then
    quita la inscripción de solicitante en recurso, si existe
    returns

extraerPrimero(recurso: Recurso) : returns (solicitante: Solicitante, orden: Number)
  where hay alguien en la espera de recurso
  then
    quita la inscripción de menor orden de recurso
    returns solicitante, orden
  where nadie espera por recurso
  then
    refuses FILA_VACIA "Nadie espera por este recurso."

restituir(recurso: Recurso, solicitante: Solicitante, orden: Number) : returns ()
  where solicitante no está en la espera de recurso
  then
    agrega la inscripción de solicitante con su orden original
    returns
  where solicitante ya está en la espera de recurso
  then
    no cambia nada
    returns
```

## Queries

```queries
_enEspera(recurso: Recurso) : many (enEspera: Solicitante)
  Quienes esperan por recurso, en orden de llegada. Ninguna fila si nadie espera.
```
