package com.caminando.cita.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;

/**
 * Alta de una cita (RF-07; CU-07).
 *
 * <p>{@code idPaciente} es opcional: sin paciente la cita queda {@code
 * DISPONIBLE} (franja abierta del especialista); con paciente queda
 * {@code PENDIENTE} directamente. La duracion es obligatoria porque no es
 * fija: la introduce Recepcion (RB-24). {@code motivo} es texto libre y
 * opcional. {@code idProcedimientoPrevisto} (ADR-103) es el procedimiento
 * que el paciente quiere, opcional; debe ser activo y de una especialidad
 * del especialista.
 */
public record SolicitudCrearCita(
        @NotNull(message = "es obligatoria") Long idSede,
        /** Nulo: «cualquier podologo», sin asignar; solo con paciente (decision del 2026-12-10). */
        Long idEspecialista,
        Long idPaciente,
        @NotNull(message = "es obligatoria") Instant fechaHoraInicio,
        @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que cero") Integer duracionMinutos,
        String motivo,
        Long idProcedimientoPrevisto,
        /** El paciente pidio a este especialista (2026-12-12); nulo es que no. Exige especialista. */
        Boolean especialistaSolicitado,
        /**
         * Registrarla aunque se cruce con otra cita del especialista (pedido de
         * la clinica del 2026-12-15): Recepcion lo confirma tras el aviso.
         * Nulo o falso: el cruce se rechaza con {@code cita_superpuesta}.
         */
        Boolean permitirCruce) {

    public boolean aceptaCruce() {
        return Boolean.TRUE.equals(permitirCruce);
    }

    public boolean pidioAlEspecialista() {
        return Boolean.TRUE.equals(especialistaSolicitado);
    }
}
