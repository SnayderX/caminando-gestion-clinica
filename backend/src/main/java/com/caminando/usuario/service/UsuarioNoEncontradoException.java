package com.caminando.usuario.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El usuario solicitado no existe. */
public class UsuarioNoEncontradoException extends RecursoNoEncontradoException {

    public UsuarioNoEncontradoException(Long id) {
        super(CodigosError.USUARIO_NO_ENCONTRADO, "No existe el usuario " + id + ".");
    }
}
