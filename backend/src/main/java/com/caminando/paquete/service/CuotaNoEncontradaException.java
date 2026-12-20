package com.caminando.paquete.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El paquete no tiene esa cuota. */
public class CuotaNoEncontradaException extends RecursoNoEncontradoException {

    public CuotaNoEncontradaException(Long idPaquete, int numero) {
        super(CodigosError.CUOTA_NO_ENCONTRADA, "El paquete " + idPaquete + " no tiene la cuota " + numero + ".");
    }
}
