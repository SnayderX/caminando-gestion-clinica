package com.caminando.historiaclinica.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * La cuenta tiene el rol Especialista pero ningun perfil profesional: fue
 * creada desde Usuarios y no desde Especialistas (ADR-094), asi que no puede
 * firmar una evaluacion.
 */
public class UsuarioSinPerfilDeEspecialistaException extends DatosNoValidosException {

    public UsuarioSinPerfilDeEspecialistaException(String identificadorAcceso) {
        super(
                CodigosError.USUARIO_SIN_PERFIL_ESPECIALISTA,
                "La cuenta " + identificadorAcceso + " no tiene perfil de especialista.");
    }
}
