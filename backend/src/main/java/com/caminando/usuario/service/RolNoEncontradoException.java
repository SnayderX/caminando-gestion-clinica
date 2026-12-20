package com.caminando.usuario.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** Alguno de los roles indicados no existe. */
public class RolNoEncontradoException extends RecursoNoEncontradoException {

    public RolNoEncontradoException(Long id) {
        super(CodigosError.ROL_NO_ENCONTRADO, "No existe el rol " + id + ".");
    }
}
