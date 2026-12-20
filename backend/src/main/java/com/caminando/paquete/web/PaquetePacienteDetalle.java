package com.caminando.paquete.web;

import com.caminando.paquete.domain.EstadoPaquete;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Paquete del paciente con lo que lleva usado y pagado (ADR-125).
 * {@code saldoPendiente} es la suma de las cuotas sin pago vigente, se deban
 * o no todavia; en un paquete abandonado se sigue debiendo.
 */
public record PaquetePacienteDetalle(
        Long id,
        String nombre,
        List<ProcedimientoDelPaqueteDetalle> procedimientos,
        SedeResumen sede,
        int sesiones,
        int sesionesUsadas,
        BigDecimal precio,
        EstadoPaquete estado,
        String motivoAbandono,
        String asignadoPor,
        Instant asignadoEn,
        String abandonadoPor,
        Instant abandonadoEn,
        int cuotasPagadas,
        int cuotasPendientes,
        BigDecimal saldoPendiente,
        List<CuotaDetalle> cuotas,
        List<SesionPaquete> sesionesDetalle) {}
