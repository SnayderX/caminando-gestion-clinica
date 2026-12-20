package com.caminando.paciente.service;

import com.caminando.common.domain.ConflictoDeDatosException;
import com.caminando.common.web.CodigosError;
import com.caminando.paciente.domain.TipoDocumento;

/**
 * Ya existe otro paciente con ese documento. Es opcional, pero cuando se
 * informa debe ser unico por tipo y numero (ADR-073; decision del 2026-12-10).
 */
public class DniPacienteDuplicadoException extends ConflictoDeDatosException {

    public DniPacienteDuplicadoException(TipoDocumento tipo, String numero) {
        super(CodigosError.DNI_DUPLICADO, "Ya existe un paciente con el " + tipo.getEtiqueta() + " " + numero + ".");
    }
}
