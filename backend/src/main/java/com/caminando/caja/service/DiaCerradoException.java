package com.caminando.caja.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;
import java.time.LocalDate;

/**
 * Un dia con la caja cerrada no admite registrar ni anular pagos, salvo al
 * Administrador (decisiones del equipo del 2026-09-13, punto 8; ADR-115).
 */
public class DiaCerradoException extends ConflictoDeDatosException {

    public DiaCerradoException(String sede, LocalDate fecha) {
        super(
                CodigosError.DIA_CERRADO,
                "La caja de " + sede + " del " + fecha
                        + " ya está cerrada: solo el Administrador puede registrar o anular pagos de ese día.");
    }
}
