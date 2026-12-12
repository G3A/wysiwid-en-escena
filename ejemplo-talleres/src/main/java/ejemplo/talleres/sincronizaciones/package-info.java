/**
 * Sincronizaciones: la composición de la aplicación, escrita como reglas declarativas «cuando … donde … entonces …»
 * que ejecuta el motor (ADR 0005). Este módulo no llama a ningún concepto: solo los registra y declara reglas.
 */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = { "motor", "catalogo", "cupo", "espera", "recordatorio", "web", "permiso" })
package ejemplo.talleres.sincronizaciones;
