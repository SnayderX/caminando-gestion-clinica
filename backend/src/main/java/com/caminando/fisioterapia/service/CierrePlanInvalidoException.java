package com.caminando.fisioterapia.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** El cierre pedido no es admisible: el estado no es de cierre, o abandonar sin motivo. */
public class CierrePlanInvalidoException extends DatosNoValidosException {

    public CierrePlanInvalidoException(String motivo) {
        super(CodigosError.CIERRE_PLAN_INVALIDO, "No se puede cerrar el plan: " + motivo + ".");
    }
}
