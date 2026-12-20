package com.caminando.paquete.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El paquete solicitado no existe, en el catalogo o en el paciente. */
public class PaqueteNoEncontradoException extends RecursoNoEncontradoException {

    public PaqueteNoEncontradoException(Long id) {
        super(CodigosError.PAQUETE_NO_ENCONTRADO, "No existe el paquete " + id + ".");
    }
}
