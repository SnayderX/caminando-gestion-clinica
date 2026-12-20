package com.caminando.sede.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/**
 * La sede esta desactivada: conserva lo que ya tiene pero no recibe citas ni
 * pacientes nuevos (ADR-111).
 */
public class SedeInactivaException extends ConflictoDeDatosException {
    public SedeInactivaException(String nombre) {
        super(CodigosError.SEDE_INACTIVA, "La sede " + nombre + " está desactivada y no recibe registros nuevos.");
    }
}
