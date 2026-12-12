# 0015 · La identidad sale de un token verificado, y los permisos son un concepto

**Estado:** aceptada · 2026-12-11

## Contexto

Hasta ahora el solicitante llegaba en la cabecera `X-Solicitante`, o en el cuerpo del pedido, y nadie lo verificaba.
Cualquiera podía inscribir o cancelar a otra persona y publicar talleres. El ejemplo lo decía («la autenticación queda
fuera»), pero el control 8.26 de ISO/IEC 27001:2022 pide que los requisitos de seguridad de una aplicación se
identifiquen y se cumplan, y este era el primero que fallaba.

Hay dos preguntas distintas: **quién** hace el pedido (autenticación) y **qué** puede hacer (autorización). En un
diseño por conceptos conviene no mezclarlas.

## Decisión

1. **Quién: un token JWT firmado, verificado en el borde.** El adaptador `http` lee `Authorization: Bearer <token>` y
   lo verifica con la clave HMAC del ambiente (`talleres.identidad.clave-hmac`, 256 bits o más): firma, algoritmo
   (`HS256`) y vigencia. Si es válido, pone su sujeto como `solicitante` en la entrada de `Web.recibir`.
   - Un token inválido, falsificado o vencido: **401**, sin abrir flujo.
   - Si el cliente manda `solicitante`, `metodo` o `ruta` en sus datos: **400**. Esos campos solo los pone el adaptador.
   - Sin token: el pedido sigue como anónimo. Si alguna regla lo atendería **con** identidad, **401**; si ninguna lo
     atendería, **404** (denegar por omisión).
   - **El token no sigue viaje**: no llega a `Web.recibir` ni al registro del motor (requisito R3).
   - Sin clave, o con una clave corta, la aplicación **no arranca** (falla cerrada).
   - Emitir tokens es trabajo de un proveedor de identidad externo; el ejemplo solo los verifica. Las pruebas los
     firman con una clave nueva en cada corrida (`IdentidadDePrueba`).
2. **Qué: un concepto nuevo, `Permiso`**, con `otorgar`, `revocar` y la consulta `_otorgado(titular, permiso)`. No
   sabe quién es nadie ni qué significa cada permiso: solo recuerda qué titular tiene qué permiso. Es independiente,
   como los demás (`allowedDependencies = {}`), y tiene su esquema `permiso`.
3. **La autorización es una consulta del «donde»**, visible en la regla y no escondida en un filtro:
   - `PublicarTaller` publica solo `donde Permiso.otorgado(quien, "publicar-talleres")`;
     `RechazarPublicacionSinPermiso` responde **403** cuando esa consulta no tiene filas (`sinFilas`).
   - `OtorgarPermiso` y `RechazarOtorgarSinPermiso` hacen lo mismo para `POST /permisos` con «administrar-permisos».
4. **El primer administrador** lo nombra el ambiente (`talleres.identidad.administrador-inicial`). Al arrancar entra un
   `Web.recibir` de método `ARRANQUE` y la regla `OtorgarAdministradorInicial` le otorga «administrar-permisos». Queda en
   el registro como cualquier otra acción. Ningún pedido HTTP puede traer ese método: el adaptador solo atiende GET y
   POST.
5. **`Motor.hayReglaPara`** cuenta solo las reglas que pueden arrancar con esa acción sola (un único patrón en el
   «cuando»). Las reglas que responden necesitan otra acción antes, así que no hacen que un pedido malformado abra un
   flujo que nadie va a responder.

## Alternativas descartadas

- **Spring Security con su cadena de filtros y `@PreAuthorize`**: la autorización quedaría en anotaciones fuera de las
  reglas, y el lector del «cuando / donde / entonces» no vería por qué una acción no ocurrió. Se usa solo su
  decodificador JWT (`spring-security-oauth2-jose`).
- **Roles dentro del token**: el proveedor de identidad pasaría a decidir permisos del negocio, y revocar uno exigiría
  esperar a que el token venza.
- **Contraseñas propias** (un concepto `Credencial`): obliga a guardar y proteger secretos que un proveedor de
  identidad ya maneja mejor.
- **Que el concepto `Web` verifique el token**: `Web` tendría que conocer un secreto y un formato de transporte, y el
  token quedaría en su estado.

## Consecuencias

- Los requisitos R1 a R4 de la [declaración de aplicabilidad](../seguridad/aplicabilidad.md) tienen prueba.
- Las lecturas públicas (`/disponibles`, `/espera`) siguen sin token; `/recordatorios` lo exige porque su regla usa el
  solicitante.
- Las reglas pasan de 20 a 26 y los conceptos, de 5 a 6.
- Producción necesita un proveedor de identidad que firme con la misma clave. Pasar a claves asimétricas (JWKS) cambia
  solo el constructor de `Identidad`.

## Verificación

`IdentidadTest` (R1, R3, R4 y la falla cerrada), `PermisosPorReglasTest` (R2 y el administrador inicial),
`PermisoPrincipioOperacionalTest`, `ConformidadDeEspecificacionesTest` (`Permiso.md` coincide con `Permisos`) y
`SincronizacionesTest` (26 reglas).
