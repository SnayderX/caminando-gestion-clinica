package com.caminando.security.web;

import com.caminando.common.web.CodigosError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Respuesta 401 uniforme cuando falta el token o no es valido.
 */
@Component
public class PuntoEntradaNoAutenticado implements AuthenticationEntryPoint {

    private final EscritorRespuestaError escritor;

    public PuntoEntradaNoAutenticado(EscritorRespuestaError escritor) {
        this.escritor = escritor;
    }

    @Override
    public void commence(
            HttpServletRequest peticion, HttpServletResponse respuesta, AuthenticationException excepcion)
            throws IOException {
        escritor.escribir(
                peticion,
                respuesta,
                HttpStatus.UNAUTHORIZED,
                CodigosError.NO_AUTENTICADO,
                "Se requiere un token de acceso válido.");
    }
}
