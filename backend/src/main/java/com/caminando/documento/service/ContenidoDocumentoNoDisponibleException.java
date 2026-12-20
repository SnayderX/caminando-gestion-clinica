package com.caminando.documento.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/**
 * El documento esta registrado pero su archivo no aparece en el almacenamiento.
 * Indica una inconsistencia entre la base y el almacen, no un error del usuario.
 */
public class ContenidoDocumentoNoDisponibleException extends RecursoNoEncontradoException {

    public ContenidoDocumentoNoDisponibleException(String referencia) {
        super(
                CodigosError.CONTENIDO_DOCUMENTO_NO_DISPONIBLE,
                "El contenido del documento no está disponible: " + referencia + ".");
    }
}
