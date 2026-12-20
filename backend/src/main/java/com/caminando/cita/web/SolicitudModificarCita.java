package com.caminando.cita.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Modificacion o reprogramacion de una cita (RF-09; CU-08): fecha, hora,
 * duracion, especialista y procedimiento previsto (ADR-103, opcional; nulo
 * lo quita). Solo se admite mientras la cita esta {@code DISPONIBLE} o
 * {@code PENDIENTE} (RB-10).
 *
 * <p>{@code motivoCambio} es opcional (pedido de la clinica del 2026-12-14;
 * antes obligatorio, ADR-124): si viene, queda en el historial de la cita.
 */
public record SolicitudModificarCita(
        /** Nulo: «cualquier podologo», sin asignar (2026-12-15); solo en una cita con paciente. */
        Long idEspecialista,
        @NotNull(message = "es obligatoria") Instant fechaHoraInicio,
        @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que cero") Integer duracionMinutos,
        Long idProcedimientoPrevisto,
        @Size(max = 2000, message = "supera los {max} caracteres") String motivoCambio,
        /**
         * El paciente pidio a este especialista (2026-12-12). Nulo lo deja como
         * estaba, salvo que cambie el especialista: entonces se quita.
         */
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

    public SolicitudModificarCita {
        motivoCambio = motivoCambio == null || motivoCambio.isBlank() ? null : motivoCambio.trim();
    }
}
