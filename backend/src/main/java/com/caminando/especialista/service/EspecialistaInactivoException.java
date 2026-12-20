package com.caminando.especialista.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El especialista tiene la cuenta desactivada y no se le pueden agendar
 * citas (ADR-094). Desactivar la cuenta es la unica forma de baja (ADR-090):
 * sus citas pasadas se conservan, pero no recibe nuevas.
 */
public class EspecialistaInactivoException extends DatosNoValidosException {

    public EspecialistaInactivoException(Long idEspecialista) {
        super(
                CodigosError.ESPECIALISTA_INACTIVO,
                "El especialista " + idEspecialista + " está inactivo y no puede recibir citas.");
    }
}
