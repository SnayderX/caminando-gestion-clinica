package com.caminando.especialista.web;

import com.caminando.especialista.domain.Especialidad;

/** Especialidad del catalogo (ADR-060), para elegirla en el formulario de especialista. */
public record EspecialidadResumen(Long id, String nombre) {

    public static EspecialidadResumen desde(Especialidad especialidad) {
        return new EspecialidadResumen(especialidad.getId(), especialidad.getNombre());
    }
}
