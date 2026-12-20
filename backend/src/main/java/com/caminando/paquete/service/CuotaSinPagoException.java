package com.caminando.paquete.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** La cuota no tiene un pago vigente que anular. */
public class CuotaSinPagoException extends ConflictoDeDatosException {

    public CuotaSinPagoException(int numero) {
        super(CodigosError.CUOTA_SIN_PAGO, "La cuota " + numero + " no tiene un pago vigente.");
    }
}
