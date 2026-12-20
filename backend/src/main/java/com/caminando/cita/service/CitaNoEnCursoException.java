package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * «Terminar ahora» (reunion con el cliente del 2026-10-08, ADR-122) solo
 * adelanta el fin de una cita que ya empezo y todavia no acabo: antes de su
 * inicio no hay atencion que terminar, y despues de su fin no queda horario
 * que liberar.
 */
public class CitaNoEnCursoException extends ConflictoDeDatosException {

    public CitaNoEnCursoException(Long idCita) {
        super(
                CodigosError.CITA_NO_EN_CURSO,
                "La cita " + idCita + " no está en curso: solo se termina antes entre su hora de inicio y su hora de fin.");
    }
}
