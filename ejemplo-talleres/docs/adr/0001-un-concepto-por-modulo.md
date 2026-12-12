# 0001 · Un concepto por módulo, sin dependencias entre conceptos

**Estado:** aceptada · 2026-12-11

## Contexto

El ejemplo sigue el patrón de conceptos y sincronizaciones: cada concepto se entiende y se cambia sin conocer a los
demás, y la aplicación es la suma de sus conceptos más las reglas que los unen. Si esa independencia queda solo en la
documentación, el primer atajo (un concepto que llama a otro) la rompe sin que nadie lo note.

## Decisión

1. Cada concepto (`catalogo`, `cupo`, `espera`, `recordatorio`, `web`, `permiso`) es un **módulo de aplicación de Spring
   Modulith** con `allowedDependencies = {}`: **no dependen de nada**, ni de otros conceptos ni del
   motor.
2. `motor` ejecuta y registra las acciones y evalúa las reglas (ADR 0005). Tampoco depende de nada: los conceptos le
   llegan registrados por nombre.
3. `sincronizaciones` es la **composición**: registra los conceptos en el motor y declara las reglas. Es el único módulo
   que conoce a los conceptos, y solo para registrarlos: no llama a ninguno.
4. `http` es el adaptador: convierte pedidos HTTP en la acción `Web.recibir` (ADR 0007). Solo conoce al motor.

## Alternativas descartadas

- **Paquetes por capa** (`controller`, `service`, `repository`): parte el código por técnica, no por lo que entiende el
  usuario.
- **Un microservicio por concepto**: la independencia se obtiene dentro de un proceso; la red agregaría latencia,
  despliegues y fallas parciales.
- **Que los conceptos publiquen sus propios eventos**: los ataría a un mecanismo de mensajería. En el patrón, el registro
  de lo ocurrido es del motor, no del concepto.

## Consecuencias

- Un concepto se puede probar arrancando solo su módulo, sin motor y sin reglas.
- Agregar una dependencia entre conceptos rompe la compilación de las pruebas de arquitectura.

## Verificación

`ArquitecturaTest.conceptosIndependientes` ejecuta `ApplicationModules.verify()`.
