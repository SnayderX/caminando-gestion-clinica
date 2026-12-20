package com.caminando.caja.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

public class CierreNoEncontradoException extends RecursoNoEncontradoException {

    public CierreNoEncontradoException(Long id) {
        super(CodigosError.CIERRE_NO_ENCONTRADO, "No existe el cierre de caja " + id + ".");
    }
}
