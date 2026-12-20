package com.caminando.sede.web;

import com.caminando.sede.domain.Sede;

/**
 * Sede tal como la muestran las respuestas de la API: lo justo para
 * identificarla en pantalla. {@code activa} permite que los selectores no
 * ofrezcan una sede inactiva para citas ni pacientes nuevos (ADR-111).
 */
public record SedeResumen(Long id, String codigo, String nombre, boolean activa) {
    public static SedeResumen desde(Sede sede) {
        return new SedeResumen(sede.getId(), sede.getCodigo(), sede.getNombre(), sede.isActiva());
    }
}
