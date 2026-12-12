# Recordatorio

## Purpose

Que nadie olvide algo que tiene fecha.

## Principle

Si se programa un recordatorio para una persona sobre un asunto en cierto instante, a partir de ese instante aparece
como vencido para ella, salvo que se lo cancele antes. Programar otra vez el mismo asunto mueve la fecha.

## Types

```types
external Destinatario
  A quién se le recuerda algo; un identificador opaco.

external Asunto
  Sobre qué se recuerda; un identificador opaco.
```

## State

```state
a set of Avisos with
  a destinatario Destinatario
  an asunto Asunto
  a cuando DateTime
  unique destinatario and asunto
```

## Actions

```actions
programar(destinatario: Destinatario, asunto: Asunto, cuando: DateTime) : returns ()
  where no hay aviso de destinatario sobre asunto
  then
    agrega un aviso para destinatario sobre asunto en cuando
    returns
  where ya hay aviso de destinatario sobre asunto
  then
    mueve ese aviso a cuando
    returns

cancelar(destinatario: Destinatario, asunto: Asunto) : returns ()
  where true
  then
    quita el aviso de destinatario sobre asunto, si existe
    returns
```

## Queries

```queries
_pendientesDe(destinatario: Destinatario) : many (destinatario: Destinatario, asunto: Asunto, cuando: DateTime)
  Los avisos de destinatario, ordenados por cuando. Ninguna fila si no tiene.

_vencidos(ahora: DateTime) : many (destinatario: Destinatario, asunto: Asunto, cuando: DateTime)
  Los avisos cuyo instante es anterior o igual a ahora, de cualquier destinatario.
```
