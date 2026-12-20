package com.caminando.inventario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** Los datos del producto no cuadran entre si: se vende sin precio, por ejemplo. */
public class ProductoInvalidoException extends DatosNoValidosException {

    private ProductoInvalidoException(String mensaje) {
        super(CodigosError.PRODUCTO_INVALIDO, mensaje);
    }

    public static ProductoInvalidoException sinPrecioDeVenta() {
        return new ProductoInvalidoException("Un producto que se vende necesita precio de venta.");
    }
}
