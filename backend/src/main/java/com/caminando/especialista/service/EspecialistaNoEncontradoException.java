package com.caminando.especialista.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El especialista solicitado no existe. */
public class EspecialistaNoEncontradoException extends RecursoNoEncontradoException {

    public EspecialistaNoEncontradoException(Long id) {
        super(CodigosError.ESPECIALISTA_NO_ENCONTRADO, "No existe el especialista " + id + ".");
    }
}
