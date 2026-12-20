package com.caminando.documento.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * El documento es una receta y una receta emitida es inmutable (RB-33,
 * ADR-101): la excepcion de borrado de ADR-081 no la alcanza. Para corregirla
 * se emite otra.
 */
public class DocumentoNoEliminableException extends ConflictoDeDatosException {

    public DocumentoNoEliminableException(Long idDocumento) {
        super(
                CodigosError.DOCUMENTO_NO_ELIMINABLE,
                "El documento " + idDocumento + " es una receta y no se elimina; para corregirla, emite otra.");
    }
}
