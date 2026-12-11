package ejemplo.talleres.recordatorio;

import java.time.Instant;
import java.util.UUID;

/** Un recordatorio programado: para quién, sobre qué y cuándo. */
public record Pendiente(UUID destinatario, UUID asunto, Instant cuando) {}
