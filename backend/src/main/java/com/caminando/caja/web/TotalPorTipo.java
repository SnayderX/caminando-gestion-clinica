package com.caminando.caja.web;

import com.caminando.pago.domain.TipoPago;
import java.math.BigDecimal;

/**
 * Lo cobrado por concepto (venta, atencion, anticipo; ADR-114) en el dia:
 * importe original, descuento y monto cobrado de los pagos vigentes.
 */
public record TotalPorTipo(
        TipoPago tipo, String etiqueta, int cantidad, BigDecimal importeOriginal, BigDecimal descuento, BigDecimal monto) {}
