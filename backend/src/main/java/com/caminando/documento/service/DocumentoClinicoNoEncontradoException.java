package com.caminando.documento.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El documento no existe, o no pertenece a la historia clinica indicada. */
public class DocumentoClinicoNoEncontradoException extends RecursoNoEncontradoException {

    public DocumentoClinicoNoEncontradoException(Long id) {
        super(CodigosError.DOCUMENTO_NO_ENCONTRADO, "No existe el documento clínico " + id + ".");
    }
}
