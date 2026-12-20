package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El especialista elegido no trabaja en la sede de la cita (RB-05, ADR-007):
 * la relacion Especialista-Sede ya persistida es la que decide si puede
 * atender ahi.
 */
public class EspecialistaNoPerteneceASedeException extends DatosNoValidosException {

    public EspecialistaNoPerteneceASedeException(Long idEspecialista, Long idSede) {
        super(
                CodigosError.ESPECIALISTA_NO_PERTENECE_SEDE,
                "El especialista " + idEspecialista + " no trabaja en la sede " + idSede + ".");
    }
}
