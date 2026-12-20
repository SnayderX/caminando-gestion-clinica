package com.caminando.inventario.web;

import com.caminando.inventario.domain.TipoMovimiento;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Entrada, salida o ajuste de inventario (RF-26). En entrada y salida,
 * {@code cantidad} es lo que entra o sale (mayor que cero); en ajuste, la
 * cantidad real contada, y el sistema registra la diferencia. El motivo es
 * obligatorio siempre: todo movimiento dice por que.
 */
public record SolicitudRegistrarMovimiento(
        @NotNull(message = "es obligatorio") TipoMovimiento tipo,
        @NotNull(message = "es obligatoria") Long idSede,
        @NotNull(message = "es obligatorio") Long idProducto,
        @NotNull(message = "es obligatoria") @Min(value = 0, message = "no puede ser negativa") Integer cantidad,
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "supera los {max} caracteres")
                String motivo) {

    public SolicitudRegistrarMovimiento {
        motivo = motivo == null ? null : motivo.trim();
        if (motivo != null && motivo.isEmpty()) {
            motivo = null;
        }
    }
}
