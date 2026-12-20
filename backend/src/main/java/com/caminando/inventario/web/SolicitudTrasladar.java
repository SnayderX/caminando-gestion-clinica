package com.caminando.inventario.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Traslado de un producto entre dos sedes (RB-29), en una sola operacion. */
public record SolicitudTrasladar(
        @NotNull(message = "es obligatorio") Long idProducto,
        @NotNull(message = "es obligatoria") Long idSedeOrigen,
        @NotNull(message = "es obligatoria") Long idSedeDestino,
        @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que cero") Integer cantidad,
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String motivo) {

    public SolicitudTrasladar {
        motivo = motivo == null ? null : motivo.trim();
        if (motivo != null && motivo.isEmpty()) {
            motivo = null;
        }
    }
}
