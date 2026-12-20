package com.caminando.especialista.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** La especialidad indicada no existe en el catalogo (ADR-060). */
public class EspecialidadNoEncontradaException extends RecursoNoEncontradoException {

    public EspecialidadNoEncontradaException(Long id) {
        super(CodigosError.ESPECIALIDAD_NO_ENCONTRADA, "No existe la especialidad " + id + ".");
    }
}
