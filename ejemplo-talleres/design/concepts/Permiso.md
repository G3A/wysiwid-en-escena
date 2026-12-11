# Permiso

## Purpose

Que solo quien está autorizado pueda hacer lo que no puede hacer cualquiera.

## Principle

Si se otorga un permiso a un titular, a partir de ese momento el titular lo tiene, y lo sigue teniendo hasta que se lo
revoque. Otorgar dos veces lo mismo deja un solo permiso; un titular al que nunca se le otorgó nada no tiene ninguno.

## Types

```types
external Titular
  A quién se le otorga; un identificador opaco, el mismo que identifica a la persona en el token.
```

## State

```state
a set of Otorgamientos with
  a titular Titular
  a permiso String
  unique titular and permiso
```

## Actions

```actions
otorgar(titular: Titular, permiso: String) : returns ()
  where titular no tiene permiso
  then
    agrega permiso a titular
    returns
  where titular ya tiene permiso
  then
    no cambia nada
    returns

revocar(titular: Titular, permiso: String) : returns ()
  where true
  then
    quita permiso a titular, si lo tiene
    returns
```

## Queries

```queries
_otorgado(titular: Titular, permiso: String) : optional (titular: Titular, permiso: String)
  El permiso, si titular lo tiene. Sin fila si nunca se le otorgó o si se le revocó.
```
