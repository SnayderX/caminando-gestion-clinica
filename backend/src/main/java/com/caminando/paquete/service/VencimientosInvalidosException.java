package com.caminando.paquete.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** Los vencimientos no son uno por cuota del paquete. */
public class VencimientosInvalidosException extends DatosNoValidosException {

    public VencimientosInvalidosException(int esperados) {
        super(CodigosError.VENCIMIENTOS_INVALIDOS, "Indica un vencimiento por cuota: " + esperados + ".");
    }
}
