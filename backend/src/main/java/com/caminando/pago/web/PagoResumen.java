package com.caminando.pago.web;

import com.caminando.pago.domain.EstadoPago;
import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.TipoPago;
import java.math.BigDecimal;

/**
 * Lo justo de un pago para un listado (la tarjeta de la agenda, ADR-114):
 * que cobra, cuanto y si sigue vigente.
 */
public record PagoResumen(
        Long id,
        TipoPago tipo,
        EstadoPago estado,
        /** Nulo si el pago se dividio entre metodos (decision del 2026-12-10). */
        MetodoPago metodo,
        /** «Efectivo» o «Efectivo S/ 50.00 + Yape S/ 30.00». */
        String descripcionMetodo,
        BigDecimal monto) {

    public static PagoResumen desde(Pago pago) {
        return pago == null
                ? null
                : new PagoResumen(
                        pago.getId(),
                        pago.getTipo(),
                        pago.getEstado(),
                        pago.getMetodo(),
                        pago.descripcionMetodo(),
                        pago.getMonto());
    }
}
