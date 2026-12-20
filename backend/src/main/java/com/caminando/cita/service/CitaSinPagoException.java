package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** No hay pago que anular: la cita nunca se cobro (ADR-114). Si el ultimo ya esta anulado, es {@code pago_ya_anulado}. */
public class CitaSinPagoException extends ConflictoDeDatosException {

    public CitaSinPagoException(Long idCita) {
        super(CodigosError.CITA_SIN_PAGO, "La cita " + idCita + " no tiene ningún pago que anular.");
    }
}
