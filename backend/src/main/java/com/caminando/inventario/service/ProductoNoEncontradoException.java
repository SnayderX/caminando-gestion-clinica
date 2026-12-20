package com.caminando.inventario.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

public class ProductoNoEncontradoException extends RecursoNoEncontradoException {

    public ProductoNoEncontradoException(Long id) {
        super(CodigosError.PRODUCTO_NO_ENCONTRADO, "No existe el producto " + id + ".");
    }
}
