package com.caminando.pago.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Un pago anulado no se anula dos veces: la primera anulacion ya devolvio lo que habia que devolver. */
public class PagoYaAnuladoException extends ConflictoDeDatosException {

    public PagoYaAnuladoException(Long id) {
        super(CodigosError.PAGO_YA_ANULADO, "El pago " + id + " ya está anulado.");
    }
}
