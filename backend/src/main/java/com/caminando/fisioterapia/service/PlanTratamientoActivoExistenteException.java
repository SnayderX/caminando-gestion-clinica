package com.caminando.fisioterapia.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** El paciente ya tiene un plan activo: solo puede haber uno a la vez (Fase 2, ADR-097). */
public class PlanTratamientoActivoExistenteException extends ConflictoDeDatosException {

    public PlanTratamientoActivoExistenteException(String codigoPaciente) {
        super(
                CodigosError.PLAN_TRATAMIENTO_ACTIVO_EXISTENTE,
                "El paciente " + codigoPaciente + " ya tiene un plan de tratamiento activo; ciérralo antes de abrir otro.");
    }
}
