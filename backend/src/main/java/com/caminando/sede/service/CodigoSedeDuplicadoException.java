package com.caminando.sede.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Ya existe otra sede con ese codigo (unico, {@code uq_sede_codigo}). */
public class CodigoSedeDuplicadoException extends ConflictoDeDatosException {
    public CodigoSedeDuplicadoException(String codigo) {
        super(CodigosError.SEDE_CODIGO_DUPLICADO, "Ya existe una sede con el código " + codigo + ".");
    }
}
