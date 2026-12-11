-- Motor de sincronizaciones (ADR 0005, 0006 y 0007).
CREATE SCHEMA motor;

-- Cada acción ocurrida, con su flujo y su procedencia: la cadena causal se lee de aquí.
CREATE TABLE motor.ocurrencia (
    id            uuid        PRIMARY KEY DEFAULT uuidv7(),
    flujo         uuid        NOT NULL,
    concepto      text        NOT NULL,
    accion        text        NOT NULL,
    entrada       text        NOT NULL,   -- JSON
    salida        text        NOT NULL,   -- JSON
    regla         text,                   -- nula: acción pedida desde afuera (raíz del flujo)
    disparo       text,                   -- clave del disparo que la pidió
    registrada_en timestamptz NOT NULL
);

CREATE INDEX ON motor.ocurrencia (flujo, registrada_en, id);

-- Cada disparo de una regla, una sola vez por clave (ADR 0006).
CREATE TABLE motor.disparo (
    clave          text        PRIMARY KEY,   -- regla + ':' + ocurrencias que cumplieron el «cuando»
    regla          text        NOT NULL,
    flujo          uuid        NOT NULL,
    completaciones text        NOT NULL,
    creado_en      timestamptz NOT NULL DEFAULT now()
);
