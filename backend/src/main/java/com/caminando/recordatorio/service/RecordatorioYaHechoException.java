package com.caminando.recordatorio.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;

/** Un recordatorio se marca hecho una sola vez. */
public class RecordatorioYaHechoException extends ConflictoDeDatosException {

    public RecordatorioYaHechoException(Long id) {
        super(CodigosError.RECORDATORIO_YA_HECHO, "El recordatorio " + id + " ya estaba hecho.");
    }
}
