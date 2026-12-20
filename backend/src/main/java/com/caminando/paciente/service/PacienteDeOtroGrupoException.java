package com.caminando.paciente.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El paciente es de un grupo de sedes que no comparte pacientes con la sede
 * de la operacion (ADR-127): no se le puede agendar, vender ni asignar un
 * paquete alli. Solo lo ve quien ve a los dos grupos, el Administrador; para
 * el resto, el paciente ni siquiera existe.
 */
public class PacienteDeOtroGrupoException extends DatosNoValidosException {

    public PacienteDeOtroGrupoException(String codigoPaciente, String sede) {
        super(
                CodigosError.PACIENTE_DE_OTRO_GRUPO,
                "El paciente " + codigoPaciente + " es de una sede que no comparte pacientes con " + sede + ".");
    }
}
