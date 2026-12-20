package com.caminando.atencion.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** La cita indicada todavia no tiene una atencion registrada. */
public class AtencionNoEncontradaException extends RecursoNoEncontradoException {

    public AtencionNoEncontradaException(Long idCita) {
        super(CodigosError.ATENCION_NO_ENCONTRADA, "La cita " + idCita + " no tiene una atencion registrada.");
    }
}
