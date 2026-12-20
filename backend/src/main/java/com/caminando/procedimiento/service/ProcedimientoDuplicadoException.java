package com.caminando.procedimiento.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Ya hay un procedimiento con ese nombre en la misma especialidad ({@code uq_procedimiento_nombre_especialidad}). */
public class ProcedimientoDuplicadoException extends ConflictoDeDatosException {

    public ProcedimientoDuplicadoException(String nombre) {
        super(
                CodigosError.PROCEDIMIENTO_DUPLICADO,
                "Ya existe un procedimiento llamado " + nombre + " en esa especialidad.");
    }
}
