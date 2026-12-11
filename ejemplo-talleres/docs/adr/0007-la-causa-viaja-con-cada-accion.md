# 0007 · Toda acción queda registrada con su flujo y su procedencia, y todo pedido externo entra por el concepto Web

**Estado:** aceptada · 2026-12-11

## Contexto

Una solicitud dispara una cadena de acciones en varios conceptos. Para que las reglas la puedan emparejar y para
depurarla, hay que saber qué acciones pertenecen a la misma solicitud y quién pidió cada una. Y para que la composición
sea completa, también la entrada y la salida de la aplicación tienen que ser acciones que las reglas ven.

## Decisión

1. **Toda acción ejecutada por el motor queda registrada** en `motor.ocurrencia`, con:
   - concepto, acción, entrada y salida (en JSON);
   - **flujo**: la solicitud a la que pertenece;
   - **regla** que la pidió (nula si vino de afuera) y la **clave del disparo** (ADR 0006);
   - **estado**: `completada`, con su salida, o `fallida`, con la clase y el mensaje de la excepción.
   Una acción que falla deja su intento registrado **en una transacción nueva**, porque la suya se revierte: la
   procedencia queda completa también para las fallas. El motor hace `flush` dentro de la acción, así que un rechazo de la
   base (por ejemplo, un `CHECK`) cuenta como falla de esa acción y no de otra. Las reglas solo emparejan ocurrencias
   `completada`.
2. Una acción pedida por una regla **hereda el flujo** de las ocurrencias que cumplieron el «cuando».
3. **Todo pedido externo es una acción del concepto `Web`**: `Web.recibir(entrada)` abre el flujo y
   `Web.responder(solicitud, estado, cuerpo)` lo cierra. Las reglas deciden qué se hace con cada pedido y con qué se
   responde. Los conceptos `Web` y de negocio no saben de HTTP.
4. **El adaptador `http`** convierte cada pedido en `Web.recibir` de un flujo nuevo, espera su `Web.responder` (hasta
   10 s) y lo devuelve, con el flujo en la cabecera `X-Flujo`. Un `POST` lleva sus datos en el cuerpo JSON; un `GET`, en
   los parámetros de la URL. Si ninguna regla puede arrancar con ese pedido (una regla de un solo patrón que escuche ese
   método y esa ruta con esos campos), responde 404 sin abrir flujo, o 401 si la habría con una identidad. El
   solicitante lo pone el adaptador a partir de un token verificado (ADR 0015).
5. **Las lecturas también pasan por reglas**: un `GET` es un pedido más; la regla consulta los conceptos en su «donde»,
   reúne las filas y responde (ADR 0005). Así toda lectura queda registrada con su flujo, igual que una escritura.
6. La cadena causal de un flujo se lee con `Motor.registro(flujo)`.

## Alternativas descartadas

- **Controladores que llaman a los conceptos**: la entrada quedaría fuera de las reglas, y el mapeo de desenlaces a
  respuestas, escondido en un `switch` del controlador.
- **Llevar el flujo en un `ScopedValue` y copiarlo en eventos de cada concepto**: obligaría a los conceptos a publicar
  eventos y a conocer el flujo. En el registro del motor, el concepto no sabe nada de eso.
- **Registrar solo las acciones que alguna regla escucha**: dejaría huecos en la procedencia.
- **Lecturas directas a las consultas, sin reglas ni flujo**: más rápidas, pero dejarían la mitad de la aplicación fuera
  del modelo y del registro. Si alguna lectura necesitara ese rendimiento, se decidiría para ella.
- **Registrar el intento antes de ejecutar y el desenlace después, en dos transacciones**: haría visibles las acciones en
  curso, pero cada acción necesitaría dos conexiones a la vez y el pool se agotaría bajo carga. Registrar la falla aparte,
  solo cuando ocurre, da la misma procedencia sin ese costo.

## Consecuencias

- Las rutas HTTP las define la composición, no un controlador: una ruta nueva es una regla nueva.
- El registro crece con cada acción; su retención es una decisión de operación pendiente.

## Verificación

- `SincronizacionesTest.cancelarPromueveAlPrimeroEnEspera_yLaCadenaCausalQuedaRegistrada`: lee la cadena
  `Web.recibir → Cupo.liberar → ListaDeEspera.extraerPrimero → Cupo.tomar → Web.responder`, con la regla de cada paso.
- `AdaptadorHttpTest`: el flujo completo por HTTP, una lectura por `GET`, la cabecera `X-Flujo` y el 404 de una ruta o un
  pedido que ninguna regla escucha.
- `LecturasTest`: cada lectura deja su `Web.recibir` y su `Web.responder` en el registro, con la regla que respondió.
- `FallasTest`: una acción pedida desde afuera y otra pedida por una regla fallan, y las dos quedan registradas como
  `fallida`, la segunda con su regla. Sin el registro de la falla, la prueba no pasa.
