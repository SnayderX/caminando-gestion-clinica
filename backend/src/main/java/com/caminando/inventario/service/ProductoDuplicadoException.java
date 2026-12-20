package com.caminando.inventario.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Ya hay un producto con ese nombre; el catalogo no admite dos iguales. */
public class ProductoDuplicadoException extends ConflictoDeDatosException {

    public ProductoDuplicadoException(String nombre) {
        super(CodigosError.PRODUCTO_DUPLICADO, "Ya existe un producto llamado \"" + nombre + "\".");
    }
}
