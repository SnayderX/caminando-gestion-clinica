package com.caminando.fisioterapia.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * La atencion no puede ser una sesion de tratamiento: el especialista de la
 * cita no es de Fisioterapia o el paciente no tiene un plan activo (RF-25).
 */
public class SesionNoAplicableException extends DatosNoValidosException {

    public SesionNoAplicableException(String motivo) {
        super(CodigosError.SESION_NO_APLICABLE, "La atención no puede vincularse al plan de tratamiento: " + motivo + ".");
    }
}
