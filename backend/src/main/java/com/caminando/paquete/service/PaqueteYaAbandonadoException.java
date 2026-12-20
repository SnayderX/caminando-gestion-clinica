package com.caminando.paquete.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Un paquete se abandona una sola vez. */
public class PaqueteYaAbandonadoException extends ConflictoDeDatosException {

    public PaqueteYaAbandonadoException(Long id) {
        super(CodigosError.PAQUETE_YA_ABANDONADO, "El paquete " + id + " ya estaba abandonado.");
    }
}
