package com.caminando.cita.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * Todavia no hay nada que cobrar: la cita no tiene atencion registrada y su
 * procedimiento previsto no es de Biomecanica, el unico que se cobra por
 * adelantado (decisiones del equipo del 2026-09-13, ADR-114).
 */
public class CitaSinImporteException extends ConflictoDeDatosException {

    public CitaSinImporteException(Long idCita) {
        super(
                CodigosError.CITA_SIN_IMPORTE,
                "La cita " + idCita + " aún no tiene atención registrada: no hay importe que cobrar.");
    }
}
