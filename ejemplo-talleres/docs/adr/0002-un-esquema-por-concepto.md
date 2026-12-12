# 0002 · Un esquema PostgreSQL por módulo; el SQL no cruza esquemas

**Estado:** aceptada · 2026-12-11

## Contexto

Separar el código no alcanza si dos módulos leen o escriben las mismas tablas: el acoplamiento se muda a la base. Los
conceptos son genéricos en los tipos que relacionan (Cupo no sabe qué es un taller), así que entre ellos solo viajan
identificadores.

## Decisión

1. Cada módulo con estado tiene **su esquema** (`catalogo`, `cupo`, `espera`, `recordatorio`, `web`, `permiso`, `motor`) y es su
   único lector y escritor.
2. **Sin claves foráneas entre esquemas.** Dentro de un esquema, sí (`cupo.asignacion → cupo.recurso`).
3. Los otros conceptos se nombran por **identificadores opacos** (`uuid`), sin restricción hacia su tabla.
4. Las entidades JPA declaran su esquema (`@Table(schema = "cupo", …)`) y solo mapean tablas de ese esquema.
5. Lo que una regla necesita saber de un concepto lo pide por una **consulta** del concepto en el «donde» (ADR 0005),
   nunca por SQL ni JPQL.

## Alternativas descartadas

- **Un usuario de base por esquema, sin permisos sobre los demás.** Es la garantía más fuerte, pero exige un
  `DataSource` por módulo y rompe la transacción compartida entre la acción y su registro (ADR 0005). Queda como mejora
  si un concepto se separa a otra base.
- **Claves foráneas entre esquemas**: atan un concepto al otro y lo hacen imposible de reutilizar.

## Consecuencias

- Un concepto se puede copiar a otra aplicación con su esquema y sus migraciones.
- La consistencia entre conceptos no la garantiza la base: la mantienen las reglas (ADR 0005 a 0008).

## Verificación

`SqlNoCruzaEsquemasTest` revisa los bloques de texto (JPQL y SQL nativo) de cada módulo y falla si nombran el esquema
de otro. Que las entidades no sean públicas impide además que otro módulo las use (ADR 0012).
