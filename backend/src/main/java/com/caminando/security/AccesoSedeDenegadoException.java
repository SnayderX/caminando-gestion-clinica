package com.caminando.security;

import org.springframework.security.access.AccessDeniedException;

/**
 * El usuario autenticado intento operar sobre una sede que no tiene asignada.
 * La comprobacion se realiza siempre en el backend (ADR-026, RNF-02).
 */
public class AccesoSedeDenegadoException extends AccessDeniedException {

    private final transient Long idSede;

    public AccesoSedeDenegadoException(Long idSede) {
        super("El usuario no tiene acceso a la sede solicitada.");
        this.idSede = idSede;
    }

    public Long getIdSede() {
        return idSede;
    }
}
