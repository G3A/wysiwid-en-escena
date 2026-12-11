# Catalogo

## Purpose

Dar a conocer qué se ofrece y desde cuándo, para que alguien pueda decidir si le interesa.

## Principle

Si se publica una oferta con su título, su inicio y su capacidad, a partir de ese momento se puede consultar cuándo
empieza. Una oferta que nunca se publicó no tiene inicio.

## Types

```types
```

## State

```state
a set of Ofertas with
  a titulo String
  an inicio DateTime
  a capacidad Number
```

## Actions

```actions
publicar(titulo: String, inicio: DateTime, capacidad: Number) : returns (oferta: Oferta)
  where true
  then
    agrega una oferta nueva con titulo, inicio y capacidad
    returns oferta
```

## Queries

```queries
_inicio(oferta: Oferta) : optional (inicio: DateTime)
  Cuándo empieza oferta. Sin fila si oferta nunca se publicó.
```
