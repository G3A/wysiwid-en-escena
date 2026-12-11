# Web

## Purpose

Atender los pedidos que llegan de afuera y darle a cada uno su respuesta.

## Principle

Si llega una solicitud y después se la responde, quien la hizo recibe esa respuesta. Una solicitud no se responde dos
veces: el segundo intento se rechaza y vale la primera respuesta.

## Types

```types
opaque Entrada
  Lo que trae el pedido tal como llegó: método, ruta, solicitante y datos. Las reglas leen sus campos. El solicitante
  lo pone el adaptador a partir de un token verificado; el token no forma parte de la entrada.

opaque Cuerpo
  El contenido de una respuesta.
```

## State

```state
a set of Solicitudes with
  an entrada Entrada
  an optional estado Number
  an optional respuesta Cuerpo
alias Solicitud for Solicitudes
```

## Actions

```actions
recibir(entrada: Entrada) : returns (solicitud: Solicitud)
  where true
  then
    agrega una solicitud con entrada, todavía sin respuesta
    returns solicitud

responder(solicitud: Solicitud, estado: Number, cuerpo: Cuerpo) : returns ()
  where solicitud existe y no tiene respuesta
  then
    guarda estado y cuerpo como su respuesta
    returns
  where solicitud ya tiene respuesta
  then
    refuses YA_RESPONDIDA "La solicitud ya fue respondida."
  where solicitud no existe
  then
    refuses DESCONOCIDA "No hay tal solicitud."
```

## Queries

```queries
_respuesta(solicitud: Solicitud) : optional (estado: Number, cuerpo: Cuerpo)
  La respuesta dada a solicitud. Sin fila si todavía no se respondió o si no existe.
```
