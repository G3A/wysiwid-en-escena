package ejemplo.talleres.web;

/** Resultado de responder. */
public sealed interface ResultadoRespuesta {

    record Respondida() implements ResultadoRespuesta {}

    /** La solicitud ya tenía respuesta: no se responde dos veces. */
    record YaRespondida() implements ResultadoRespuesta {}

    record Desconocida() implements ResultadoRespuesta {}
}
