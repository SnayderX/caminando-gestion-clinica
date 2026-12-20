package com.caminando.paciente.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * Marcar a un paciente como problematico exige decir por que (reunion con el
 * cliente del 2026-09-04): la marca sin motivo no le sirve a quien la lee.
 */
public class MotivoProblematicoObligatorioException extends DatosNoValidosException {

    public MotivoProblematicoObligatorioException() {
        super(CodigosError.MOTIVO_PROBLEMATICO_OBLIGATORIO, "Indica el motivo por el que el paciente es problemático.");
    }
}
