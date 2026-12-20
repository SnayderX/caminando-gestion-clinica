package com.caminando.venta.web;

import com.caminando.paciente.web.PacienteResumen;
import com.caminando.pago.domain.EstadoPago;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Una venta completa (CU-21). {@code paciente} es nulo si compro alguien sin
 * ficha. {@code estado} es el de su pago: una venta se anula anulando el pago.
 */
public record VentaDetalle(
        Long id,
        SedeResumen sede,
        PacienteResumen paciente,
        List<LineaVentaDetalle> lineas,
        BigDecimal total,
        EstadoPago estado,
        PagoDetalle pago,
        String registradoPor,
        Instant registradoEn) {}
