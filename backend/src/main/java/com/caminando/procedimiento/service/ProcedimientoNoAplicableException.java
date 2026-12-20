package com.caminando.procedimiento.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El procedimiento no se puede registrar en esta atencion: esta inactivo o no
 * es de ninguna especialidad del especialista de la cita (RB-27).
 */
public class ProcedimientoNoAplicableException extends DatosNoValidosException {

    public ProcedimientoNoAplicableException(String nombre, String motivo) {
        super(CodigosError.PROCEDIMIENTO_NO_APLICABLE, "El procedimiento " + nombre + " " + motivo + ".");
    }
}
