package com.caminando.cita.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** La cita solicitada no existe. */
public class CitaNoEncontradaException extends RecursoNoEncontradoException {

    public CitaNoEncontradaException(Long id) {
        super(CodigosError.CITA_NO_ENCONTRADA, "No existe la cita " + id + ".");
    }
}
