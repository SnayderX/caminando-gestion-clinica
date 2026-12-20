package com.caminando.security.web;

import com.caminando.usuario.web.RestriccionesUsuario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credenciales enviadas en el login. La contrasena viaja solo en esta peticion
 * y nunca se persiste en claro (ADR-047).
 */
public record SolicitudLogin(
        @NotBlank(message = "es obligatorio")
                @Size(max = RestriccionesUsuario.MAX_IDENTIFICADOR_ACCESO, message = "supera los {max} caracteres")
                String identificadorAcceso,
        @NotBlank(message = "es obligatoria") String contrasena) {}
