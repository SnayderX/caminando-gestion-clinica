package com.caminando.usuario.web;

import com.caminando.sede.web.SedeResumen;
import java.time.Instant;
import java.util.List;

/**
 * Usuario tal como lo consulta, crea o edita el Administrador (CU-02).
 *
 * <p>A diferencia de {@link UsuarioResumen}, que trae {@code nombreParaMostrar}
 * ya resuelto para pintarlo, aqui van {@code nombres}/{@code apellidos} en
 * crudo porque el formulario de edicion necesita precargar esos dos campos por
 * separado.
 *
 * <p>{@code bloqueadoHasta}: hasta cuando no puede entrar por cinco intentos
 * fallidos (decision del 2026-12-12); nulo si puede.
 */
public record UsuarioDetalle(
        Long id,
        String identificadorAcceso,
        String nombres,
        String apellidos,
        boolean activo,
        List<RolResumen> roles,
        List<SedeResumen> sedes,
        Instant bloqueadoHasta) {}
