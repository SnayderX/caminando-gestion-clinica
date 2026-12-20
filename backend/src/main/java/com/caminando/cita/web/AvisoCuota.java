package com.caminando.cita.web;

import com.caminando.paciente.web.PacienteResumen;
import com.caminando.paquete.web.EstadoCuota;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Cuota de un paquete vendido en la sede, vencida o por vencer, sin pago vigente (ADR-125). */
public record AvisoCuota(
        PacienteResumen paciente,
        Long idPaquete,
        String paquete,
        int numero,
        int cuotas,
        BigDecimal importe,
        LocalDate venceEl,
        EstadoCuota estado) {}
