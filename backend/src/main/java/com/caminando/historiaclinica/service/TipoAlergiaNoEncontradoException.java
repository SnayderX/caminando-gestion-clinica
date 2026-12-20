package com.caminando.historiaclinica.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El codigo de alergia no esta en la lista fija (ADR-097). */
public class TipoAlergiaNoEncontradoException extends RecursoNoEncontradoException {

    public TipoAlergiaNoEncontradoException(String codigo) {
        super(CodigosError.TIPO_ALERGIA_NO_ENCONTRADO, "No existe el tipo de alergia " + codigo + ".");
    }
}
