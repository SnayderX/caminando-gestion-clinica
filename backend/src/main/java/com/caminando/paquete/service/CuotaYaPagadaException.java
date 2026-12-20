package com.caminando.paquete.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** La cuota ya tiene un pago vigente; para corregirlo se anula primero. */
public class CuotaYaPagadaException extends ConflictoDeDatosException {

    public CuotaYaPagadaException(int numero) {
        super(CodigosError.CUOTA_YA_PAGADA, "La cuota " + numero + " ya está pagada.");
    }
}
