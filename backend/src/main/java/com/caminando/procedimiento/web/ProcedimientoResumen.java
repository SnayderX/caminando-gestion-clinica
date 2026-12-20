package com.caminando.procedimiento.web;

import com.caminando.procedimiento.domain.Procedimiento;

/** Procedimiento tal como se identifica dentro de otras respuestas, por ejemplo el previsto de una cita (ADR-103). */
public record ProcedimientoResumen(Long id, String nombre) {

    public static ProcedimientoResumen desde(Procedimiento procedimiento) {
        return new ProcedimientoResumen(procedimiento.getId(), procedimiento.getNombre());
    }
}
