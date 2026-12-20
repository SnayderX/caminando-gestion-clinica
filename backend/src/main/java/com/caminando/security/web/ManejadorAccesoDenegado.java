package com.caminando.security.web;

import com.caminando.common.web.CodigosError;
import com.caminando.security.AccesoSedeDenegadoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Respuesta 403 uniforme cuando el usuario esta autenticado pero no autorizado,
 * distinguiendo el caso de alcance por sede.
 */
@Component
public class ManejadorAccesoDenegado implements AccessDeniedHandler {

    private final EscritorRespuestaError escritor;

    public ManejadorAccesoDenegado(EscritorRespuestaError escritor) {
        this.escritor = escritor;
    }

    @Override
    public void handle(
            HttpServletRequest peticion, HttpServletResponse respuesta, AccessDeniedException excepcion)
            throws IOException {
        boolean esSede = excepcion instanceof AccesoSedeDenegadoException;
        escritor.escribir(
                peticion,
                respuesta,
                HttpStatus.FORBIDDEN,
                esSede ? CodigosError.ACCESO_SEDE_DENEGADO : CodigosError.ACCESO_DENEGADO,
                esSede
                        ? "El usuario no tiene acceso a la sede solicitada."
                        : "El usuario no tiene permisos para esta operación.");
    }
}
