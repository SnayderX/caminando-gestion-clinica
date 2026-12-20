package com.caminando.sede.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** La sede indicada no existe. */
public class SedeNoEncontradaException extends RecursoNoEncontradoException {

    public SedeNoEncontradaException(Long id) {
        super(CodigosError.SEDE_NO_ENCONTRADA, "No existe la sede " + id + ".");
    }
}
