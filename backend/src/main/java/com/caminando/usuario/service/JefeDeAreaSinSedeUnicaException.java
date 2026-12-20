package com.caminando.usuario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * El Jefe de area administra exactamente una sede (reunion con el cliente del
 * 2026-10-08, ADR-123): una cuenta con ese rol lleva una sola sede asignada.
 */
public class JefeDeAreaSinSedeUnicaException extends DatosNoValidosException {

    public JefeDeAreaSinSedeUnicaException() {
        super(CodigosError.JEFE_AREA_UNA_SEDE, "Un Jefe de área tiene asignada exactamente una sede.");
    }
}
