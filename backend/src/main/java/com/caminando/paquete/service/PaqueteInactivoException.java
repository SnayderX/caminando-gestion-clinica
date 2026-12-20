package com.caminando.paquete.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Un paquete desactivado del catalogo no se asigna a pacientes nuevos. */
public class PaqueteInactivoException extends ConflictoDeDatosException {

    public PaqueteInactivoException(String nombre) {
        super(CodigosError.PAQUETE_INACTIVO, "El paquete " + nombre + " está desactivado.");
    }
}
