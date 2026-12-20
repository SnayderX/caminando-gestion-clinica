package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * Un «No asistio» se deshace hasta el dia de la cita, tambien en citas
 * proximas (decision del 2026-12-14); de una cita de un dia anterior queda fija.
 */
public class InasistenciaFueraDePlazoException extends DatosNoValidosException {

    public InasistenciaFueraDePlazoException() {
        super(
                CodigosError.INASISTENCIA_FUERA_DE_PLAZO,
                "No se puede deshacer el «No asistió» de una cita de un día anterior.");
    }
}
