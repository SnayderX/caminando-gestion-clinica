package com.caminando.reporte.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/** El rango de fechas del reporte no es admisible (ADR-116): la fecha final es anterior a la inicial, o el rango supera 366 dias. */
public class ReporteRangoInvalidoException extends DatosNoValidosException {

    public ReporteRangoInvalidoException() {
        super(
                CodigosError.REPORTE_RANGO_INVALIDO,
                "El rango de fechas no es válido: la fecha final debe ser igual o posterior a la inicial, "
                        + "y el rango no puede superar 366 días.");
    }
}
