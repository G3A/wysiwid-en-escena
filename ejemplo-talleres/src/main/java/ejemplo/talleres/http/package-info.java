/**
 * Adaptador HTTP: convierte cada pedido HTTP en la acción raíz {@code Web.recibir} de un flujo nuevo, espera su
 * {@code Web.responder} y lo devuelve. No llama a ningún concepto de negocio (ADR 0007).
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = "motor")
package ejemplo.talleres.http;
