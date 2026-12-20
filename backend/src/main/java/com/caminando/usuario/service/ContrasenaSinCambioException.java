package com.caminando.usuario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** La contrasena nueva es la misma que la actual: no hay nada que cambiar (ADR-113). */
public class ContrasenaSinCambioException extends DatosNoValidosException {

    public ContrasenaSinCambioException() {
        super(CodigosError.CONTRASENA_SIN_CAMBIO, "La contraseña nueva debe ser distinta de la actual.");
    }
}
