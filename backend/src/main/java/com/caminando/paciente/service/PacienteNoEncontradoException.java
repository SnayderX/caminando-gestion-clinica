package com.caminando.paciente.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El paciente solicitado no existe. */
public class PacienteNoEncontradoException extends RecursoNoEncontradoException {

    public PacienteNoEncontradoException(Long id) {
        super(CodigosError.PACIENTE_NO_ENCONTRADO, "No existe el paciente " + id + ".");
    }
}
