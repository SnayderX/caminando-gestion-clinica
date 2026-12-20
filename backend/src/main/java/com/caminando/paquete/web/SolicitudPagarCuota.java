package com.caminando.paquete.web;

import com.caminando.pago.domain.MetodoPago;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Cobro de una cuota (ADR-125), igual que el de una cita (ADR-114): el metodo
 * y un descuento opcional con su motivo. El importe es el de la cuota.
 */
public record SolicitudPagarCuota(
        @NotNull(message = "es obligatorio") MetodoPago metodoPago,
        BigDecimal descuento,
        @Size(max = 2000, message = "supera los {max} caracteres") String motivoDescuento) {

    public SolicitudPagarCuota {
        motivoDescuento = motivoDescuento == null ? null : motivoDescuento.trim();
        if (motivoDescuento != null && motivoDescuento.isEmpty()) {
            motivoDescuento = null;
        }
    }
}
