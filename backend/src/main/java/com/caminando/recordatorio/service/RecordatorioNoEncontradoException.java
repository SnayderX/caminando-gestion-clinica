package com.caminando.recordatorio.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El recordatorio solicitado no existe. */
public class RecordatorioNoEncontradoException extends RecursoNoEncontradoException {

    public RecordatorioNoEncontradoException(Long id) {
        super(CodigosError.RECORDATORIO_NO_ENCONTRADO, "No existe el recordatorio " + id + ".");
    }
}
