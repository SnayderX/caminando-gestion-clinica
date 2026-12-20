package com.caminando.historiaclinica.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/**
 * El paciente existe pero no tiene historia clinica. Solo deberia ocurrir con
 * datos manipulados fuera de la aplicacion: el alta la crea siempre y la
 * migracion la creo para los pacientes anteriores (ADR-038).
 */
public class HistoriaClinicaNoEncontradaException extends RecursoNoEncontradoException {

    public HistoriaClinicaNoEncontradaException(Long idPaciente) {
        super(
                CodigosError.HISTORIA_CLINICA_NO_ENCONTRADA,
                "El paciente " + idPaciente + " no tiene historia clínica.");
    }
}
