package com.caminando.cita.web;

import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.ParteDePago;
import com.caminando.venta.web.SolicitudRegistrarVenta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Cobro de una cita (ADR-114): el metodo con que ya se cobro (RB-26) y un
 * descuento opcional con su motivo. El importe no viene: lo decide el
 * backend (la atencion registrada o el anticipo de Biomecanica).
 *
 * <p>Pago dividido (decision del 2026-12-10): en lugar de {@code metodoPago}
 * llegan {@code partes}, cada una con su metodo y su monto, que entre todas
 * suman lo que se cobra. Si llegan las dos, mandan las partes.
 *
 * <p>Productos (pedido de la clinica del 2026-12-16): lo que el paciente
 * lleva se suma al cobro y las partes cubren el total. El precio cambiado y
 * el descuento son solo de la atencion; los productos van a precio de
 * catalogo.
 */
public record SolicitudRegistrarPagoCita(
        MetodoPago metodoPago,
        BigDecimal descuento,
        @Size(max = 2000, message = "supera los {max} caracteres") String motivoDescuento,
        @Size(max = 5, message = "admite hasta {max} métodos") List<@Valid Parte> partes,
        /**
         * Lo que se cobra, si Recepcion cambia el precio (pedido de la clinica
         * del 2026-12-15): mas o menos que el importe, sin motivo. Nulo: el
         * importe, con el descuento si lo hay.
         */
        @DecimalMin(value = "0.00", message = "no puede ser negativo")
                @Digits(integer = 8, fraction = 2, message = "admite hasta {fraction} decimales")
                BigDecimal precio,
        @Size(max = 50, message = "admite hasta {max} productos")
                List<SolicitudRegistrarVenta.@Valid LineaSolicitud> productos) {

    public SolicitudRegistrarPagoCita {
        productos = productos == null ? List.of() : List.copyOf(productos);
        motivoDescuento = motivoDescuento == null ? null : motivoDescuento.trim();
        if (motivoDescuento != null && motivoDescuento.isEmpty()) {
            motivoDescuento = null;
        }
        partes = partes == null ? List.of() : List.copyOf(partes);
    }

    /** Las partes que pide el cobro; sin partes, una sola con el metodo y sin monto (todo). */
    public List<ParteDePago.Datos> partesDelPago() {
        if (!partes.isEmpty()) {
            return partes.stream().map(parte -> new ParteDePago.Datos(parte.metodo(), parte.monto())).toList();
        }
        return metodoPago == null ? List.of() : List.of(new ParteDePago.Datos(metodoPago, null));
    }

    public record Parte(@NotNull(message = "es obligatorio") MetodoPago metodo, BigDecimal monto) {}
}
