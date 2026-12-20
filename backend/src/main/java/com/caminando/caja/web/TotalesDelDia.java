package com.caminando.caja.web;

import com.caminando.pago.web.PagoDetalle;
import java.math.BigDecimal;
import java.util.List;

/**
 * Los totales de un dia y una sede, recalculados de los pagos en cada
 * consulta (ADR-115): lo cobrado, lo descontado y lo esperado en efectivo de
 * los pagos vigentes, agrupados por metodo y por tipo; aparte, los anulados
 * ese dia como informacion; y la lista completa de pagos del dia, para la
 * pantalla y las exportaciones.
 *
 * @param cantidadPagos pagos vigentes (no anulados) del dia
 * @param cantidadAnulados pagos registrados ese dia y despues anulados
 * @param montoAnulado lo que sumaban esos pagos anulados
 */
public record TotalesDelDia(
        int cantidadPagos,
        BigDecimal importeOriginal,
        BigDecimal descuentos,
        BigDecimal totalCobrado,
        BigDecimal efectivoEsperado,
        List<TotalPorMetodo> porMetodo,
        List<TotalPorTipo> porTipo,
        int cantidadAnulados,
        BigDecimal montoAnulado,
        List<PagoDetalle> pagos) {}
