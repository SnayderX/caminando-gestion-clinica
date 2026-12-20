package com.caminando.procedimiento.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El procedimiento solicitado no existe. */
public class ProcedimientoNoEncontradoException extends RecursoNoEncontradoException {

    public ProcedimientoNoEncontradoException(Long id) {
        super(CodigosError.PROCEDIMIENTO_NO_ENCONTRADO, "No existe el procedimiento " + id + ".");
    }
}
