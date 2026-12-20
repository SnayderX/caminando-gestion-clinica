package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * El especialista ya tiene otra cita activa que se cruza con el horario
 * solicitado: no se permite dejarlo doblemente ocupado.
 */
public class CitaSuperpuestaException extends ConflictoDeDatosException {

    public CitaSuperpuestaException(Long idEspecialista) {
        super(
                CodigosError.CITA_SUPERPUESTA,
                "El especialista " + idEspecialista + " ya tiene una cita en ese horario.");
    }
}
