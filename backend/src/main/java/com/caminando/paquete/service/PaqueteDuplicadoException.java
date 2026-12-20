package com.caminando.paquete.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Ya hay un paquete con ese nombre en el catalogo ({@code uq_paquete_nombre}). */
public class PaqueteDuplicadoException extends ConflictoDeDatosException {

    public PaqueteDuplicadoException(String nombre) {
        super(CodigosError.PAQUETE_DUPLICADO, "Ya existe un paquete llamado " + nombre + ".");
    }
}
