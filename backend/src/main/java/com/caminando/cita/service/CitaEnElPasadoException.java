package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * No se agenda ni se reprograma una cita en un dia anterior a hoy (RB-35):
 * el mismo dia vale a cualquier hora, para registrar lo que no se registro a
 * tiempo. Solo el Administrador puede regularizar un dia pasado.
 */
public class CitaEnElPasadoException extends DatosNoValidosException {

    public CitaEnElPasadoException() {
        super(
                CodigosError.CITA_EN_EL_PASADO,
                "No se puede agendar una cita en un día anterior a hoy. Solo el Administrador puede registrarla.");
    }
}
