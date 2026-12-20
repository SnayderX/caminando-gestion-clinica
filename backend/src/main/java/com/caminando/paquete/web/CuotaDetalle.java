package com.caminando.paquete.web;

import com.caminando.pago.web.PagoDetalle;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Una cuota del paquete con su situacion y su ultimo pago, vigente o anulado (ADR-125). */
public record CuotaDetalle(int numero, BigDecimal importe, LocalDate venceEl, EstadoCuota estado, PagoDetalle pago) {}
