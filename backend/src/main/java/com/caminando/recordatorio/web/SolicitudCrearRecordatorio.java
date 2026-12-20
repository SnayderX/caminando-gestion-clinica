package com.caminando.recordatorio.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Nota de recordatorio con fecha desde la ficha del paciente (ADR-125). */
public record SolicitudCrearRecordatorio(
        @NotNull(message = "es obligatoria") LocalDate fecha,
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String texto) {

    public SolicitudCrearRecordatorio {
        texto = texto == null ? null : texto.trim();
    }
}
