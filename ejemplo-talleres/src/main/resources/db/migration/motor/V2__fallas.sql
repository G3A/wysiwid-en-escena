-- ADR 0007: una acción que falla también queda registrada, con su falla; su salida queda vacía.
-- ADR 0010: migración hacia adelante; no se edita V1__motor.
ALTER TABLE motor.ocurrencia ADD COLUMN estado text NOT NULL DEFAULT 'completada'
    CHECK (estado IN ('completada', 'fallida'));
ALTER TABLE motor.ocurrencia ADD COLUMN falla text;
ALTER TABLE motor.ocurrencia ALTER COLUMN salida DROP NOT NULL;
