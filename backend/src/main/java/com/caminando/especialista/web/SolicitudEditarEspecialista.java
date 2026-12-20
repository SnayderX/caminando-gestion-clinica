package com.caminando.especialista.web;

import com.caminando.usuario.web.RestriccionesUsuario;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Edicion de un especialista (CU-04): nombre, sedes y especialidades.
 *
 * <p>Las credenciales no se editan aqui, igual que en {@code
 * SolicitudEditarUsuario}; el estado activo/inactivo tiene sus propias
 * transiciones ({@code /activar}, {@code /desactivar}).
 */
public record SolicitudEditarEspecialista(
        @Size(max = RestriccionesUsuario.MAX_NOMBRES, message = "supera los {max} caracteres") String nombres,
        @Size(max = RestriccionesUsuario.MAX_APELLIDOS, message = "supera los {max} caracteres") String apellidos,
        @NotEmpty(message = "es obligatoria al menos una sede") List<Long> idsSedes,
        List<Long> idsEspecialidades) {

    public SolicitudEditarEspecialista {
        nombres = RestriccionesUsuario.normalizar(nombres);
        apellidos = RestriccionesUsuario.normalizar(apellidos);
        idsSedes = idsSedes == null ? List.of() : List.copyOf(idsSedes);
        idsEspecialidades = idsEspecialidades == null ? List.of() : List.copyOf(idsEspecialidades);
    }
}
