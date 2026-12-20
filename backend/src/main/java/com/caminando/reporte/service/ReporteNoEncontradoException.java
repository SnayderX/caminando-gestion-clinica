package com.caminando.reporte.service;

import com.caminando.common.domain.RecursoNoEncontradoException;
import com.caminando.common.web.CodigosError;

/** No existe un reporte con ese nombre (ADR-116): los cinco nombres validos los fija {@link ServicioReportes}. */
public class ReporteNoEncontradoException extends RecursoNoEncontradoException {

    public ReporteNoEncontradoException(String nombre) {
        super(CodigosError.REPORTE_NO_ENCONTRADO, "No existe el reporte \"" + nombre + "\".");
    }
}
