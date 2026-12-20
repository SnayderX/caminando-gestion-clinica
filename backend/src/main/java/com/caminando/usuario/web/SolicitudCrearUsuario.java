package com.caminando.usuario.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Alta de una cuenta de usuario (CU-02). Solo el Administrador la ejecuta.
 *
 * <p>La contraseña la fija el propio Administrador, igual que en el bootstrap
 * del primer administrador (ADR-058): no hay infraestructura de correo/SMS
 * para una contraseña temporal. Al menos un rol es obligatorio -- una cuenta
 * sin ninguno no podría hacer nada en el sistema (ADR-053); las sedes son
 * opcionales porque el Administrador no figura en {@code usuario_sede}
 * (ADR-055).
 */
public record SolicitudCrearUsuario(
        @NotBlank(message = "es obligatorio")
                @Size(max = RestriccionesUsuario.MAX_IDENTIFICADOR_ACCESO, message = RestriccionesUsuario.MENSAJE_LARGO)
                String identificadorAcceso,
        @NotBlank(message = "es obligatoria")
                @Size(
                        min = RestriccionesUsuario.MIN_CONTRASENA,
                        max = RestriccionesUsuario.MAX_CONTRASENA,
                        message = RestriccionesUsuario.MENSAJE_CONTRASENA)
                String contrasena,
        @Size(max = RestriccionesUsuario.MAX_NOMBRES, message = RestriccionesUsuario.MENSAJE_LARGO) String nombres,
        @Size(max = RestriccionesUsuario.MAX_APELLIDOS, message = RestriccionesUsuario.MENSAJE_LARGO)
                String apellidos,
        @NotEmpty(message = "es obligatorio al menos un rol") List<Long> idsRoles,
        List<Long> idsSedes) {

    public SolicitudCrearUsuario {
        identificadorAcceso = RestriccionesUsuario.normalizar(identificadorAcceso);
        nombres = RestriccionesUsuario.normalizar(nombres);
        apellidos = RestriccionesUsuario.normalizar(apellidos);
        idsRoles = idsRoles == null ? List.of() : List.copyOf(idsRoles);
        idsSedes = idsSedes == null ? List.of() : List.copyOf(idsSedes);
    }
}
