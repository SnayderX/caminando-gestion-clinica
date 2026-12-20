package com.caminando.cita.web;

import jakarta.validation.constraints.NotNull;

/** Asigna un paciente a una cita {@code DISPONIBLE}, que pasa a {@code PENDIENTE}. */
public record SolicitudAsignarPaciente(@NotNull(message = "es obligatorio") Long idPaciente) {}
