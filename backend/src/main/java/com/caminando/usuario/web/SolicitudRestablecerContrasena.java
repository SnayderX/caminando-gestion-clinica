package com.caminando.usuario.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Restablecimiento de la contrasena de otra cuenta por el Administrador
 * (ADR-113). No pide la anterior: quien la olvido no puede darla.
 */
public record SolicitudRestablecerContrasena(
        @NotBlank(message = "es obligatoria")
                @Size(
                        min = RestriccionesUsuario.MIN_CONTRASENA,
                        max = RestriccionesUsuario.MAX_CONTRASENA,
                        message = RestriccionesUsuario.MENSAJE_CONTRASENA)
                String contrasenaNueva) {}
