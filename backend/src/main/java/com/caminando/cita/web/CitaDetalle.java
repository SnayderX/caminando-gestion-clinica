package com.caminando.cita.web;

import com.caminando.cita.domain.ConfirmacionCita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.domain.EstadoCobro;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.procedimiento.web.ProcedimientoResumen;
import com.caminando.sede.web.SedeResumen;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Cita completa, con la observacion de inasistencia cuando aplica (RB-11) y
 * el procedimiento previsto al agendar, si lo hay (ADR-103).
 *
 * <p>Su cobro (ADR-114): {@code pago} es el ultimo pago, vigente o anulado
 * (nulo si nunca se cobro); {@code importeACobrar} es lo que costaria antes
 * del descuento (la atencion o el anticipo de Biomecanica), nulo si aun no
 * hay nada que cobrar; {@code estadoCobro} lo resume para la pantalla.
 */
public record CitaDetalle(
        Long id,
        SedeResumen sede,
        EspecialistaResumen especialista,
        PacienteResumen paciente,
        Instant fechaHoraInicio,
        Instant fechaHoraFin,
        int duracionMinutos,
        EstadoCita estado,
        ConfirmacionCita confirmacion,
        Instant enConsultaDesde,
        String observacionInasistencia,
        String motivo,
        ProcedimientoResumen procedimientoPrevisto,
        PagoDetalle pago,
        BigDecimal importeACobrar,
        EstadoCobro estadoCobro,
        boolean especialistaSolicitado) {}
