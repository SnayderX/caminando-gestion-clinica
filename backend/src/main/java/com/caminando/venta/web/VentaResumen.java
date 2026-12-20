package com.caminando.venta.web;

import com.caminando.paciente.web.PacienteResumen;
import com.caminando.pago.domain.EstadoPago;
import com.caminando.pago.domain.MetodoPago;
import java.math.BigDecimal;
import java.time.Instant;

/** Una venta en el listado de la sede: quien compro (nulo sin ficha), cuanto, como se pago y su estado. */
public record VentaResumen(
        Long id,
        PacienteResumen paciente,
        int cantidadProductos,
        BigDecimal total,
        MetodoPago metodoPago,
        EstadoPago estado,
        String registradoPor,
        Instant registradoEn) {}
