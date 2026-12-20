package com.caminando.usuario.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Edición de una cuenta de usuario (CU-02): nombre, roles y sedes.
 *
 * <p>Ni el identificador de acceso ni la contraseña se editan aquí -- cambiar
 * las credenciales de acceso es una operación distinta, que esta tarea no
 * cubre. El estado activo/inactivo tampoco: es una transición de estado con
 * su propio endpoint ({@code /activar}, {@code /desactivar}), igual que
 * {@code CitaController} trata sus transiciones.
 */
public record SolicitudEditarUsuario(
        @Size(max = RestriccionesUsuario.MAX_NOMBRES, message = RestriccionesUsuario.MENSAJE_LARGO) String nombres,
        @Size(max = RestriccionesUsuario.MAX_APELLIDOS, message = RestriccionesUsuario.MENSAJE_LARGO)
                String apellidos,
        @NotEmpty(message = "es obligatorio al menos un rol") List<Long> idsRoles,
        List<Long> idsSedes) {

    public SolicitudEditarUsuario {
        nombres = RestriccionesUsuario.normalizar(nombres);
        apellidos = RestriccionesUsuario.normalizar(apellidos);
        idsRoles = idsRoles == null ? List.of() : List.copyOf(idsRoles);
        idsSedes = idsSedes == null ? List.of() : List.copyOf(idsSedes);
    }
}
