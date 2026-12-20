package com.caminando.fisioterapia.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;
import com.caminando.fisioterapia.domain.EstadoPlanTratamiento;

/** La operacion exige un plan activo, y este ya esta cerrado. Un plan cerrado no se reabre. */
public class EstadoPlanInvalidoException extends ConflictoDeDatosException {

    public EstadoPlanInvalidoException(Long idPlan, EstadoPlanTratamiento estado) {
        super(
                CodigosError.ESTADO_PLAN_INVALIDO,
                "El plan de tratamiento " + idPlan + " está " + estado.etiqueta().toLowerCase() + " y ya no admite cambios.");
    }
}
