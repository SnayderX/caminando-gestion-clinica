package com.caminando.parametro.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** Un valor de parametro fuera del rango admitido (ADR-112). */
public class ParametroInvalidoException extends DatosNoValidosException {

    public ParametroInvalidoException(String mensaje) {
        super(CodigosError.PARAMETRO_INVALIDO, mensaje);
    }
}
