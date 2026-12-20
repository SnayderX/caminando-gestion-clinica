package com.caminando.usuario.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Ya existe otro usuario con ese identificador de acceso (unico, {@code uq_usuario_identificador_acceso}). */
public class IdentificadorAccesoDuplicadoException extends ConflictoDeDatosException {

    public IdentificadorAccesoDuplicadoException(String identificadorAcceso) {
        super(
                CodigosError.IDENTIFICADOR_ACCESO_DUPLICADO,
                "Ya existe un usuario con el identificador de acceso " + identificadorAcceso + ".");
    }
}
