package com.caminando.fisioterapia.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** Las sesiones previstas no pueden quedar por debajo de las ya registradas en el plan. */
public class SesionesPrevistasInvalidasException extends DatosNoValidosException {

    public SesionesPrevistasInvalidasException(int previstas, long realizadas) {
        super(
                CodigosError.SESIONES_PREVISTAS_INVALIDAS,
                "Las sesiones previstas (" + previstas + ") no pueden ser menos que las ya registradas (" + realizadas + ").");
    }
}
