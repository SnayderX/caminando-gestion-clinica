package com.caminando.cita.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Anulacion del pago de una cita (ADR-114): el pago pasa a Anulado con este motivo y la cita queda cobrable. */
public record SolicitudAnularPagoCita(
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String motivo) {

    public SolicitudAnularPagoCita {
        motivo = motivo == null ? null : motivo.trim();
        if (motivo != null && motivo.isEmpty()) {
            motivo = null;
        }
    }
}
