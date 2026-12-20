package com.caminando.usuario.service;

import com.caminando.common.domain.DatosNoValidosException;
import com.caminando.common.web.CodigosError;

/**
 * Al cambiar la propia contrasena, la actual no coincide con la guardada
 * (ADR-113). Es un 400 y no un 401: la sesion sigue siendo valida, lo que
 * falla es un dato del formulario.
 */
public class ContrasenaActualIncorrectaException extends DatosNoValidosException {

    public ContrasenaActualIncorrectaException() {
        super(CodigosError.CONTRASENA_ACTUAL_INCORRECTA, "La contraseña actual no es correcta.");
    }
}
