-- Concepto Web: cada solicitud recibida y su respuesta.
CREATE SCHEMA web;

CREATE TABLE web.solicitud (
    id            uuid        PRIMARY KEY DEFAULT uuidv7(),
    entrada       text        NOT NULL,   -- JSON: método, ruta, solicitante y datos
    estado        int,
    respuesta     text,                   -- JSON
    recibida_en   timestamptz NOT NULL,
    respondida_en timestamptz
);
