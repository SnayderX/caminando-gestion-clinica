package com.caminando.venta.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** La venta no puede registrarse tal como llega (CU-21): un producto no se vende o una cantidad no vale. */
public class VentaInvalidaException extends DatosNoValidosException {

    private VentaInvalidaException(String mensaje) {
        super(CodigosError.VENTA_INVALIDA, mensaje);
    }

    public static VentaInvalidaException productoNoVendible(String nombre, String motivo) {
        return new VentaInvalidaException("El producto " + nombre + " " + motivo + ".");
    }

    public static VentaInvalidaException cantidadNoPositiva(String nombre) {
        return new VentaInvalidaException("La cantidad de " + nombre + " debe ser mayor que cero.");
    }
}
