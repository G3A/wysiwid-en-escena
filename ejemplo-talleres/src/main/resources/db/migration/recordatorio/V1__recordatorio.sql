-- Concepto Recordatorio.
CREATE SCHEMA recordatorio;

CREATE TABLE recordatorio.recordatorio (
    id           uuid        PRIMARY KEY DEFAULT uuidv7(),
    destinatario uuid        NOT NULL,
    asunto       uuid        NOT NULL,
    cuando       timestamptz NOT NULL,
    UNIQUE (destinatario, asunto)
);

CREATE INDEX ON recordatorio.recordatorio (cuando);
