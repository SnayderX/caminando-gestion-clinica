package com.caminando.cita.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * Una cita solo pasa a «En consulta» el dia de la cita, a cualquier hora
 * (pedido de la clinica del 2026-12-14).
 */
public class ConsultaFueraDeSuDiaException extends DatosNoValidosException {

    public ConsultaFueraDeSuDiaException() {
        super(CodigosError.CONSULTA_FUERA_DE_SU_DIA, "Solo se pasa a consulta el día de la cita.");
    }
}
