package com.caminando.paquete.web;

import com.caminando.paquete.domain.ProcedimientoDelPaquete;
import com.caminando.procedimiento.web.ProcedimientoResumen;

/**
 * Un procedimiento del paquete con sus sesiones (decision del 2026-12-10).
 * {@code sesionesUsadas} solo en el paquete del paciente; en el catalogo es
 * nulo.
 */
public record ProcedimientoDelPaqueteDetalle(ProcedimientoResumen procedimiento, int sesiones, Integer sesionesUsadas) {

    public static ProcedimientoDelPaqueteDetalle desde(ProcedimientoDelPaquete uno, Integer sesionesUsadas) {
        return new ProcedimientoDelPaqueteDetalle(
                ProcedimientoResumen.desde(uno.getProcedimiento()), uno.getSesiones(), sesionesUsadas);
    }
}
