package com.caminando.especialista.web;

import com.caminando.sede.web.SedeResumen;
import java.util.List;

/**
 * Especialista con sus sedes y especialidades, para el selector de la
 * pantalla de citas (RB-05, ADR-040) y para el listado del Administrador
 * (CU-04, ADR-094).
 *
 * <p>El nombre sale de su usuario (ADR-089, ADR-090). {@code activo} es el
 * estado de esa cuenta: un especialista inactivo sigue apareciendo en el
 * listado para que su historial no desaparezca, pero no se le agendan citas.
 */
public record EspecialistaListado(
        Long id,
        String nombre,
        /** Identificador de acceso de su cuenta: distingue a dos personas con el mismo nombre. */
        String identificadorAcceso,
        boolean activo,
        List<SedeResumen> sedes,
        List<String> especialidades) {}
