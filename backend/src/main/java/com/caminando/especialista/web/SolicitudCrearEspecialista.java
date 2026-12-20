package com.caminando.especialista.web;

import com.caminando.usuario.web.RestriccionesUsuario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Alta de un especialista (RF-04, CU-04). Solo el Administrador la ejecuta.
 *
 * <p>Dar de alta un especialista implica crear su cuenta (ADR-090), asi que
 * trae las mismas credenciales que {@code SolicitudCrearUsuario} con sus
 * mismas restricciones; el rol Especialista lo pone el servicio, no el
 * formulario. Al menos una sede es obligatoria: un especialista sin sede no
 * puede recibir citas (RB-05, ADR-084). La especialidad es opcional mientras
 * la asignacion siga pendiente con el cliente (ADR-060).
 */
public record SolicitudCrearEspecialista(
        @NotBlank(message = "es obligatorio")
                @Size(max = RestriccionesUsuario.MAX_IDENTIFICADOR_ACCESO, message = "supera los {max} caracteres")
                String identificadorAcceso,
        @NotBlank(message = "es obligatoria")
                @Size(
                        min = RestriccionesUsuario.MIN_CONTRASENA,
                        max = RestriccionesUsuario.MAX_CONTRASENA,
                        message = "debe tener entre {min} y {max} caracteres")
                String contrasena,
        @Size(max = RestriccionesUsuario.MAX_NOMBRES, message = "supera los {max} caracteres") String nombres,
        @Size(max = RestriccionesUsuario.MAX_APELLIDOS, message = "supera los {max} caracteres") String apellidos,
        @NotEmpty(message = "es obligatoria al menos una sede") List<Long> idsSedes,
        List<Long> idsEspecialidades) {

    public SolicitudCrearEspecialista {
        identificadorAcceso = RestriccionesUsuario.normalizar(identificadorAcceso);
        nombres = RestriccionesUsuario.normalizar(nombres);
        apellidos = RestriccionesUsuario.normalizar(apellidos);
        idsSedes = idsSedes == null ? List.of() : List.copyOf(idsSedes);
        idsEspecialidades = idsEspecialidades == null ? List.of() : List.copyOf(idsEspecialidades);
    }
}
