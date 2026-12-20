package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * Ninguna cita cae, ni en parte, entre las 00:00 y las 06:00 (decision del
 * usuario del 2026-12-15): casi siempre es un error de a. m./p. m. Vale para
 * todos los roles, al crear, reprogramar, mover o correr citas.
 */
public class CitaEnLaMadrugadaException extends DatosNoValidosException {

    public CitaEnLaMadrugadaException() {
        super(
                CodigosError.CITA_EN_LA_MADRUGADA,
                "No se puede agendar una cita entre las 12:00 a. m. y las 6:00 a. m. Revisa si la hora es a. m. o p. m.");
    }
}
