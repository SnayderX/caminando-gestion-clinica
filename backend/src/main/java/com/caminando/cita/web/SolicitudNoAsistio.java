package com.caminando.cita.web;

import jakarta.validation.constraints.Size;

/** Registra la inasistencia de una cita {@code PENDIENTE}. La observacion es opcional (RB-11). */
public record SolicitudNoAsistio(
        @Size(max = 1000, message = "supera los {max} caracteres") String observacion) {}
