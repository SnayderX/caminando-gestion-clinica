package com.caminando.especialista.web;

import com.caminando.sede.web.SedeResumen;
import java.util.List;

/**
 * Especialista tal como lo consulta, crea o edita el Administrador (CU-04).
 *
 * <p>Trae {@code nombres}/{@code apellidos} en crudo, ademas del nombre ya
 * resuelto, porque el formulario de edicion precarga esos dos campos por
 * separado (mismo criterio que {@code UsuarioDetalle}). Las sedes son las de
 * atencion, que coinciden con las de acceso de su cuenta (ADR-094).
 */
public record EspecialistaDetalle(
        Long id,
        Long idUsuario,
        String identificadorAcceso,
        String nombre,
        String nombres,
        String apellidos,
        boolean activo,
        List<SedeResumen> sedes,
        List<EspecialidadResumen> especialidades) {}
