package com.caminando.security.web;

import com.caminando.common.web.RespuestaError;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Escribe la respuesta uniforme de error desde los filtros de Spring Security,
 * donde el manejador global de la capa web todavia no interviene.
 */
@Component
public class EscritorRespuestaError {

    private final ObjectMapper json;

    public EscritorRespuestaError(ObjectMapper json) {
        this.json = json;
    }

    public void escribir(
            HttpServletRequest peticion,
            HttpServletResponse respuesta,
            HttpStatus estado,
            String codigo,
            String mensaje)
            throws IOException {
        respuesta.setStatus(estado.value());
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(
                respuesta.getOutputStream(),
                RespuestaError.de(estado.value(), codigo, mensaje, peticion.getRequestURI()));
    }
}
