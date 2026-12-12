<!-- Control 8.32 (gestión de cambios), ADR 0014 de ejemplo-talleres. Borra lo que no aplique. -->

## Qué cambia y por qué

## Lista de chequeo

- [ ] La decisión está en un ADR (uno nuevo, o corregido en el mismo ADR) y el ADR nombra su prueba.
- [ ] Si cambia un concepto, su `design/concepts/*.md` está actualizado y `check-design` pasa.
- [ ] Escribí primero la prueba que falla y la vi fallar.
- [ ] Ninguna migración publicada cambió; las nuevas tienen su línea en `src/test/resources/migraciones.sha256`.
- [ ] Sin credenciales, claves, tokens ni datos personales reales en el cambio.
- [ ] Si toca un control de seguridad, `docs/seguridad/aplicabilidad.md` sigue siendo cierta.
- [ ] Si cambia código o ADR que la guía cita, la guía y el PDF están regenerados.

## Puertas del CI (no se aprueba con una en rojo)

`check-design` · `mvn verify` (pruebas y análisis estático) · revisión de dependencias del SBOM
