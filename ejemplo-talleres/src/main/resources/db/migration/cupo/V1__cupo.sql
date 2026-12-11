-- Concepto Cupo: un esquema propio; sin claves foráneas hacia otros esquemas.
CREATE SCHEMA cupo;

CREATE TABLE cupo.recurso (
    id          uuid PRIMARY KEY,                               -- id opaco del recurso (aquí, el taller)
    capacidad   int  NOT NULL CHECK (capacidad >= 0),
    ocupados    int  NOT NULL DEFAULT 0,
    disponibles int  GENERATED ALWAYS AS (capacidad - ocupados) VIRTUAL,
    CHECK (ocupados BETWEEN 0 AND capacidad)                    -- invariante del concepto
);

CREATE TABLE cupo.asignacion (
    id          uuid PRIMARY KEY DEFAULT uuidv7(),
    recurso     uuid NOT NULL REFERENCES cupo.recurso (id),     -- FK dentro del esquema: sí
    solicitante uuid NOT NULL,                                  -- id opaco: sin FK a otro concepto
    UNIQUE (recurso, solicitante)
);

-- Variante temporal (turnos): una persona no puede tener dos turnos que se crucen.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE cupo.turno (
    solicitante uuid      NOT NULL,
    recurso     uuid      NOT NULL,
    vigencia    tstzrange NOT NULL,
    PRIMARY KEY (solicitante, vigencia WITHOUT OVERLAPS)
);
