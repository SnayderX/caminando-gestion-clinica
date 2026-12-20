package com.caminando.usuario.web;

import com.caminando.usuario.domain.Rol;

/**
 * Rol tal como se ofrece para asignarlo a un usuario (CU-02).
 *
 * <p>Los roles iniciales son fijos (ADR-049); en Fase 1 no hay alta ni baja de
 * roles, solo su asignación a cuentas.
 */
public record RolResumen(Long id, String nombre) {

    public static RolResumen desde(Rol rol) {
        return new RolResumen(rol.getId(), rol.getNombre());
    }
}
