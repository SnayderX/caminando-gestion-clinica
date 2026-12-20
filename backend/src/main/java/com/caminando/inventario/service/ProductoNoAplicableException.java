package com.caminando.inventario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El producto no puede usarse como insumo de un procedimiento o de una
 * atencion (RB-28): esta inactivo o es solo de venta.
 */
public class ProductoNoAplicableException extends DatosNoValidosException {

    public ProductoNoAplicableException(String nombre, String motivo) {
        super(CodigosError.PRODUCTO_NO_APLICABLE, "El producto " + nombre + " " + motivo + ".");
    }
}
