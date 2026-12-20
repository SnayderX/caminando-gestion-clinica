package com.caminando.caja.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** No se cierra un dia que todavia no ha ocurrido: no hay nada que contar (ADR-115). */
public class CierreFechaInvalidaException extends DatosNoValidosException {

    public CierreFechaInvalidaException() {
        super(CodigosError.CIERRE_FECHA_INVALIDA, "No se puede cerrar la caja de un día futuro.");
    }
}
