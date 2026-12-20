package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Una cita se cobra una sola vez: para corregir un cobro se anula el pago y se registra otro (ADR-114). */
public class CitaYaPagadaException extends ConflictoDeDatosException {

    public CitaYaPagadaException(Long idCita) {
        super(CodigosError.CITA_YA_PAGADA, "La cita " + idCita + " ya tiene un pago vigente.");
    }
}
