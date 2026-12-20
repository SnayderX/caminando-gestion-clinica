package com.caminando.venta.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

public class VentaNoEncontradaException extends RecursoNoEncontradoException {

    public VentaNoEncontradaException(Long id) {
        super(CodigosError.VENTA_NO_ENCONTRADA, "No existe la venta " + id + ".");
    }
}
