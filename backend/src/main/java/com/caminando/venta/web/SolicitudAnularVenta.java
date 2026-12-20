package com.caminando.venta.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Anulacion de una venta: su pago pasa a Anulado con este motivo y el stock vuelve. */
public record SolicitudAnularVenta(
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String motivo) {

    public SolicitudAnularVenta {
        motivo = motivo == null ? null : motivo.trim();
        if (motivo != null && motivo.isEmpty()) {
            motivo = null;
        }
    }
}
