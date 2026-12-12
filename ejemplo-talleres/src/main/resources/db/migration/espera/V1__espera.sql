-- Concepto ListaDeEspera.
CREATE SCHEMA espera;

CREATE TABLE espera.inscripcion (
    id          uuid   PRIMARY KEY DEFAULT uuidv7(),
    orden       bigint GENERATED ALWAYS AS IDENTITY,            -- orden de llegada estricto
    recurso     uuid   NOT NULL,
    solicitante uuid   NOT NULL,
    UNIQUE (recurso, solicitante)
);

CREATE INDEX ON espera.inscripcion (recurso, orden);
