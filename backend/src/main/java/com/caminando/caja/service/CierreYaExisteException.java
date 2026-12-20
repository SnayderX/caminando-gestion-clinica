package com.caminando.caja.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;
import java.time.LocalDate;

/** Un dia se cierra una sola vez por sede; el cierre no se reabre ni se edita (ADR-115). */
public class CierreYaExisteException extends ConflictoDeDatosException {

    public CierreYaExisteException(String sede, LocalDate fecha) {
        super(CodigosError.CIERRE_YA_EXISTE, "La caja de " + sede + " del " + fecha + " ya está cerrada.");
    }
}
