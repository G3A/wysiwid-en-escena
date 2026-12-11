package ejemplo.talleres.permiso;

import java.util.UUID;

/** Un permiso que el titular tiene. */
public record Otorgado(UUID titular, String permiso) {}
