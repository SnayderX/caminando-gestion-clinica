package com.caminando.cita.service;

import com.caminando.cita.domain.Cita;
import com.caminando.paciente.service.AlcancePacientes;
import org.springframework.stereotype.Component;

/**
 * Las citas vistas desde los grupos de pacientes (ADR-127). Una cita cuyo
 * paciente es de un grupo que el usuario no ve no existe para el; en la agenda
 * aparece como ocupacion, sin paciente. Una cita sin paciente (Disponible) la
 * ve cualquiera con acceso a su sede, como hasta ahora.
 */
@Component
public class AlcanceCitas {

    private final AlcancePacientes pacientes;

    public AlcanceCitas(AlcancePacientes pacientes) {
        this.pacientes = pacientes;
    }

    public boolean pacienteVisible(Cita cita) {
        return cita.getPaciente() == null || pacientes.puedeVer(cita.getPaciente());
    }

    /** @throws CitaNoEncontradaException si su paciente es de un grupo que el usuario no ve */
    public Cita exigirVisible(Cita cita) {
        if (!pacienteVisible(cita)) {
            throw new CitaNoEncontradaException(cita.getId());
        }
        return cita;
    }
}
