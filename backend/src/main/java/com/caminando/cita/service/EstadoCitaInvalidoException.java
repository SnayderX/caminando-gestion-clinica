package com.caminando.cita.service;

import com.caminando.cita.domain.EstadoCita;
import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * La cita no esta en un estado que admita la operacion solicitada, por
 * ejemplo cancelar una cita ya atendida o registrar la atencion de una cita
 * que no esta pendiente (RB-09).
 */
public class EstadoCitaInvalidoException extends ConflictoDeDatosException {

    public EstadoCitaInvalidoException(Long idCita, EstadoCita actual, String operacion) {
        super(
                CodigosError.ESTADO_CITA_INVALIDO,
                "La cita " + idCita + " esta en estado " + actual + " y no admite " + operacion + ".");
    }
}
