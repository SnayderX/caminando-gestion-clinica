package com.caminando.fisioterapia.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El plan no existe o no pertenece a la historia clinica del paciente indicado. */
public class PlanTratamientoNoEncontradoException extends RecursoNoEncontradoException {

    public PlanTratamientoNoEncontradoException(Long idPlan) {
        super(CodigosError.PLAN_TRATAMIENTO_NO_ENCONTRADO, "No existe el plan de tratamiento " + idPlan + " para este paciente.");
    }
}
