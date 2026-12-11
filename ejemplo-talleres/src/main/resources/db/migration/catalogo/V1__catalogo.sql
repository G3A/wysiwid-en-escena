-- Catálogo: datos descriptivos de los talleres.
CREATE SCHEMA catalogo;

CREATE TABLE catalogo.taller (
    id        uuid        PRIMARY KEY DEFAULT uuidv7(),
    titulo    text        NOT NULL,
    inicio    timestamptz NOT NULL,
    capacidad int         NOT NULL CHECK (capacidad >= 0)
);
