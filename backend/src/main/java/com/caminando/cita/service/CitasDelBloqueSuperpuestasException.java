package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * Al correr un bloque, alguna cita chocaria con otra del especialista que no
 * se mueve: no se corre ninguna (ADR-124). El mensaje dice cuales.
 */
public class CitasDelBloqueSuperpuestasException extends ConflictoDeDatosException {

    public CitasDelBloqueSuperpuestasException(String citasQueChocan) {
        super(
                CodigosError.CITAS_DEL_BLOQUE_SUPERPUESTAS,
                "No se corrió ninguna cita: las de las " + citasQueChocan + " chocarían con otras del especialista.");
    }
}
