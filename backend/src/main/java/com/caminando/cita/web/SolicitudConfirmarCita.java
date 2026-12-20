package com.caminando.cita.web;

import com.caminando.cita.domain.ConfirmacionCita;
import jakarta.validation.constraints.NotNull;

/**
 * Resultado de la llamada al paciente (reunion con el cliente del
 * 2026-09-04): {@code CONFIRMADO} o {@code NO_CONFIRMADO}. Volver a
 * {@code PENDIENTE_CONFIRMACION} no tiene sentido y el servicio lo rechaza.
 */
public record SolicitudConfirmarCita(@NotNull(message = "es obligatoria") ConfirmacionCita confirmacion) {}
