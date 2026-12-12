# 0011 · Todo el trabajo de la aplicación corre en hilos virtuales

**Estado:** aceptada · 2026-12-11

## Contexto

El ejemplo usa Java 25, que trae los hilos virtuales como parte estable de la plataforma. Sin configurarlo, Spring Boot
sigue usando **hilos de plataforma**: una prueba lo confirmó antes de esta decisión, con Tomcat atendiendo en
`http-nio-…-exec-1` y las reglas asíncronas en `task-2`. Además, el adaptador HTTP espera la respuesta de su flujo
mientras el motor evalúa las reglas en otro hilo (ADR 0007): con hilos de plataforma, cada pedido en espera ocuparía uno.

## Decisión

1. `spring.threads.virtual.enabled: true`. Con eso, Spring Boot usa hilos virtuales para:
   - las **solicitudes HTTP** (Tomcat atiende cada una en un hilo virtual);
   - el ejecutor de **`@Async`**, donde el motor evalúa las reglas después de cada commit (ADR 0005), y donde el
     adaptador HTTP espera la respuesta de su flujo sin ocupar un hilo de plataforma;
   - el **programador de tareas** de Spring.
2. El código de la aplicación **no crea hilos ni pools de plataforma**: nada de `new Thread(…)`, `Thread.ofPlatform()`,
   `Executors.newFixedThreadPool(…)` y similares, `ThreadPoolTaskExecutor` ni `ForkJoinPool`. Si hace falta concurrencia
   explícita, se usa `Executors.newVirtualThreadPerTaskExecutor()`, como en `CupoConcurrenciaTest`.
3. No se agregan ejecutores propios para `@Async`: se usa el que configura Spring Boot.

## Alternativas descartadas

- **Pools de plataforma dimensionados a mano**: obligan a ajustar tamaños, y una regla lenta bloquea a las demás cuando el
  pool se llena.
- **Programación reactiva**: resuelve el mismo problema con otro modelo de código. El ejemplo quiere código secuencial y
  legible, y los hilos virtuales lo permiten sin pagar ese costo.

## Consecuencias

- La concurrencia real la limita el **pool de conexiones** (HikariCP, 10 por omisión), no la cantidad de hilos: los hilos
  virtuales que esperan una conexión no ocupan un hilo de plataforma mientras esperan.
- Desde Java 24 (JEP 491), `synchronized` ya no fija el hilo virtual a su hilo portador, así que el driver JDBC y las
  librerías con bloques sincronizados no anulan el beneficio.
- **Quedan hilos de plataforma que no son de la aplicación** y que esta decisión no cubre: los aceptores y el *poller*
  de Tomcat, el mantenimiento interno de HikariCP y los hilos propios de la JVM. Ninguno ejecuta código del ejemplo.

## Verificación

`HilosVirtualesTest`:
- una solicitud a Tomcat real (no MockMvc) responde desde un hilo virtual;
- la evaluación asíncrona que sigue a una acción corre en un hilo virtual;
- el código de `src/main/java` no contiene las construcciones prohibidas.

Las dos primeras pruebas fallaban antes de esta decisión.
