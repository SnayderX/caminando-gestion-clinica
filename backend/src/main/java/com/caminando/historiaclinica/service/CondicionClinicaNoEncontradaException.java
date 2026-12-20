package com.caminando.historiaclinica.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** El codigo de condicion clinica no esta en la lista fija (ADR-097). */
public class CondicionClinicaNoEncontradaException extends RecursoNoEncontradoException {

    public CondicionClinicaNoEncontradaException(String codigo) {
        super(CodigosError.CONDICION_CLINICA_NO_ENCONTRADA, "No existe la condición clínica " + codigo + ".");
    }
}
