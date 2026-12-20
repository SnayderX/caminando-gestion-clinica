package com.caminando.cita.web;

import com.caminando.cita.domain.EstadoCita;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;

/**
 * Una cita del especialista tal como se ve desde otra pantalla que solo
 * necesita saber cuando esta ocupado: la agenda del especialista destino al
 * reprogramar (reunion con el cliente del 2026-09-04).
 *
 * <p>{@code paciente} y {@code motivo} solo vienen si quien consulta tiene
 * acceso a la sede de la cita (RB-04, ADR-055); de una sede ajena se sabe que
 * esta ocupado, no con quien. {@code pacienteVisible} lo dice explicitamente
 * para que la pantalla distinga una franja Disponible (sin paciente) de una
 * cita cuyo paciente no se puede mostrar.
 */
public record OcupacionEspecialista(
        Long id,
        SedeResumen sede,
        Instant fechaHoraInicio,
        Instant fechaHoraFin,
        int duracionMinutos,
        EstadoCita estado,
        boolean pacienteVisible,
        PacienteResumen paciente,
        String motivo) {}
