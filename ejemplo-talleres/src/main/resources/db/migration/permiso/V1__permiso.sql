-- Concepto Permiso (ADR 0015): qué puede hacer cada titular, más allá de lo que puede cualquiera.
CREATE SCHEMA permiso;

CREATE TABLE permiso.otorgamiento (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    titular     uuid        NOT NULL,             -- id opaco: el sujeto del token, sin FK a otro concepto
    permiso     text        NOT NULL CHECK (permiso ~ '^[a-z]+(-[a-z]+)*$'),
    otorgado_en timestamptz NOT NULL DEFAULT now(),
    UNIQUE (titular, permiso)
);
