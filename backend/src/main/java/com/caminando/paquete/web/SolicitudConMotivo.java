package com.caminando.paquete.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Abandonar un paquete o anular el pago de una cuota (ADR-125): siempre con motivo. */
public record SolicitudConMotivo(
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String motivo) {

    public SolicitudConMotivo {
        motivo = motivo == null ? null : motivo.trim();
    }
}
