package com.caminando.pago.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El descuento no vale (decisiones del equipo del 2026-09-13, ADR-114): es
 * negativo, supera el importe o llega sin motivo. No hay tope: el motivo es
 * lo que lo justifica ante la caja y los reportes.
 */
public class DescuentoInvalidoException extends DatosNoValidosException {

    private DescuentoInvalidoException(String mensaje) {
        super(CodigosError.DESCUENTO_INVALIDO, mensaje);
    }

    public static DescuentoInvalidoException negativo() {
        return new DescuentoInvalidoException("El descuento no puede ser negativo.");
    }

    public static DescuentoInvalidoException superaElImporte() {
        return new DescuentoInvalidoException("El descuento no puede superar el importe a cobrar.");
    }

    public static DescuentoInvalidoException sinMotivo() {
        return new DescuentoInvalidoException("Un descuento necesita su motivo.");
    }
}
