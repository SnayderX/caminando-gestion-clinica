package com.caminando.usuario.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cambio de la propia contrasena (ADR-113): quien esta dentro da la actual y
 * la nueva. La confirmacion (escribirla dos veces) es cosa del formulario;
 * aqui solo llega la definitiva.
 */
public record SolicitudCambiarContrasena(
        @NotBlank(message = "es obligatoria") String contrasenaActual,
        @NotBlank(message = "es obligatoria")
                @Size(
                        min = RestriccionesUsuario.MIN_CONTRASENA,
                        max = RestriccionesUsuario.MAX_CONTRASENA,
                        message = RestriccionesUsuario.MENSAJE_CONTRASENA)
                String contrasenaNueva) {}
