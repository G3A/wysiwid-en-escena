package ejemplo.talleres.motor;

import java.util.UUID;

/** Una acción terminó y quedó registrada. Viaja por el registro de publicaciones de Spring Modulith (ADR 0005). */
public record CompletacionRegistrada(UUID ocurrencia, UUID flujo) {}
