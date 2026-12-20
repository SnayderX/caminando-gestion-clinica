package com.caminando.pago.web;

import com.caminando.pago.domain.EstadoPago;
import com.caminando.pago.domain.MetodoPago;
import com.caminando.pago.domain.Pago;
import com.caminando.pago.domain.TipoPago;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Un pago dentro de la respuesta de lo que cobra (la venta, la cita). Los
 * datos de anulacion son nulos mientras el pago sigue registrado. {@code
 * monto} es lo cobrado: {@code importeOriginal} menos {@code descuento}
 * (ADR-114); el motivo del descuento es nulo si no lo hubo.
 */
public record PagoDetalle(
        Long id,
        TipoPago tipo,
        BigDecimal importeOriginal,
        BigDecimal descuento,
        String motivoDescuento,
        BigDecimal monto,
        /** El metodo si hubo uno solo; nulo si el pago se dividio (decision del 2026-12-10). */
        MetodoPago metodo,
        /** «Efectivo» o «Efectivo S/ 50.00 + Yape S/ 30.00». */
        String descripcionMetodo,
        /** Lo cobrado con cada metodo; una sola si no se dividio. */
        List<ParteDePagoDetalle> partes,
        String concepto,
        EstadoPago estado,
        String registradoPor,
        Instant registradoEn,
        String anuladoPor,
        Instant anuladoEn,
        String motivoAnulacion) {

    public static PagoDetalle desde(Pago pago) {
        return new PagoDetalle(
                pago.getId(),
                pago.getTipo(),
                pago.getImporteOriginal(),
                pago.getDescuento(),
                pago.getMotivoDescuento(),
                pago.getMonto(),
                pago.getMetodo(),
                pago.descripcionMetodo(),
                ParteDePagoDetalle.de(pago.getPartes()),
                pago.getConcepto(),
                pago.getEstado(),
                pago.getRegistradoPor().getNombreParaMostrar(),
                pago.getRegistradoEn(),
                pago.getAnuladoPor() == null ? null : pago.getAnuladoPor().getNombreParaMostrar(),
                pago.getAnuladoEn(),
                pago.getMotivoAnulacion());
    }
}
