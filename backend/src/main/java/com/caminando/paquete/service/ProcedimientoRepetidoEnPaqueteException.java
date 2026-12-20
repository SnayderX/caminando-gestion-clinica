package com.caminando.paquete.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El mismo procedimiento figura dos veces en el paquete: sus sesiones van en
 * una sola linea ({@code uq_paquete_procedimiento}).
 */
public class ProcedimientoRepetidoEnPaqueteException extends DatosNoValidosException {

    public ProcedimientoRepetidoEnPaqueteException(String nombre) {
        super(
                CodigosError.PROCEDIMIENTO_REPETIDO_EN_PAQUETE,
                "El procedimiento " + nombre + " está dos veces en el paquete: indica sus sesiones en una sola línea.");
    }
}
