package com.caminando.security.web;

import com.caminando.security.SedeAutorizada;
import com.caminando.security.UsuarioAutenticado;
import java.util.List;

/**
 * Contexto del usuario autenticado tal como lo consume el frontend.
 *
 * <p>Incluye las sedes sobre las que puede operar para que la interfaz las
 * ofrezca, sin que ello sustituya la validacion que hace el backend en cada
 * operacion (ADR-026).
 *
 * <p>{@code nombre} es lo que la interfaz muestra (ADR-089);
 * {@code identificadorAcceso} queda para autenticarse.
 */
public record UsuarioSesion(
        Long id,
        String identificadorAcceso,
        String nombre,
        List<String> roles,
        List<String> permisos,
        List<SedeAutorizada> sedes) {

    public static UsuarioSesion desde(UsuarioAutenticado usuario) {
        return new UsuarioSesion(
                usuario.id(),
                usuario.getUsername(),
                usuario.nombre(),
                usuario.roles(),
                usuario.permisos(),
                usuario.sedes());
    }
}
