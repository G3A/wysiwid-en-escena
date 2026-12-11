/**
 * Motor de sincronizaciones: registra cada acción de un concepto con su flujo y su procedencia, y evalúa las reglas
 * declarativas «cuando … donde … entonces …» sobre esas ocurrencias (ADR 0005). No conoce ningún concepto: los recibe
 * registrados por la composición.
 */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {})
package ejemplo.talleres.motor;
