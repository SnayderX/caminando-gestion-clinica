package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * La cita no admite confirmacion (reunion con el cliente del 2026-09-04): no
 * esta Pendiente, o se registro con 7 dias o menos de anticipacion y por eso
 * nunca tuvo confirmacion que marcar.
 */
public class ConfirmacionNoAplicableException extends ConflictoDeDatosException {

    public ConfirmacionNoAplicableException(Long idCita) {
        super(CodigosError.CONFIRMACION_NO_APLICABLE, "La cita " + idCita + " no tiene confirmación que marcar.");
    }
}
