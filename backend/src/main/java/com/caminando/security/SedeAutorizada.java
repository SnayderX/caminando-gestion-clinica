package com.caminando.security;

/**
 * Sede sobre la que el usuario autenticado puede operar (RB-04). {@code activa}
 * deja que los formularios no ofrezcan una sede desactivada para citas ni
 * pacientes nuevos (ADR-111); la regla la exige el backend igual.
 */
public record SedeAutorizada(Long id, String codigo, String nombre, boolean activa) {}
