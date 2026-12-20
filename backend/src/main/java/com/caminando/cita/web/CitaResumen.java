package com.caminando.cita.web;

import com.caminando.cita.domain.ConfirmacionCita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.pago.web.PagoResumen;
import com.caminando.procedimiento.web.ProcedimientoResumen;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;

/**
 * Cita tal como aparece en la agenda y en los listados. {@code procedimientoPrevisto} es opcional (ADR-103).
 * {@code confirmacion} (reunion del 2026-09-04) es nula cuando la cita no la necesita.
 * {@code pago} (ADR-114) es el ultimo pago de la cita, vigente o anulado; nulo si nunca se cobro.
 * {@code pacienteVisible} es falso cuando el paciente es de un grupo de sedes que quien consulta no ve
 * (ADR-127): la cita llega como ocupacion, sin paciente, motivo ni pago. Pasa con las de Biomecanica de
 * otra sede, que se ven en la agenda de todas las sedes del podologo (ADR-106).
 * {@code pacienteNuevo} (decision del 2026-12-08) dice si es la primera vez del paciente: no tenia
 * ninguna cita atendida antes de esta ni visitas atendidas en el sistema anterior (ADR-129). Falso
 * sin paciente o si no es visible.
 */
public record CitaResumen(
        Long id,
        SedeResumen sede,
        EspecialistaResumen especialista,
        PacienteResumen paciente,
        boolean pacienteVisible,
        boolean pacienteNuevo,
        Instant fechaHoraInicio,
        Instant fechaHoraFin,
        int duracionMinutos,
        EstadoCita estado,
        ConfirmacionCita confirmacion,
        Instant enConsultaDesde,
        String motivo,
        ProcedimientoResumen procedimientoPrevisto,
        PagoResumen pago,
        boolean especialistaSolicitado) {}
