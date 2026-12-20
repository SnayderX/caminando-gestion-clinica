package com.caminando.atencion.web;

import jakarta.validation.constraints.NotNull;

/**
 * Corregir quien atendio una cita ya atendida (pedido de la clinica del
 * 2026-12-16): a veces se registra la atencion sin mirar y queda con el
 * especialista equivocado. Sin motivo; queda en el historial de la cita.
 *
 * @param permitirCruce corregirlo aunque el especialista tenga otra cita a
 *                      esa hora, tras el aviso (como al cambiarlo antes de
 *                      atender). Nulo o falso: el cruce se rechaza con
 *                      {@code cita_superpuesta}.
 */
public record SolicitudCorregirEspecialista(
        @NotNull(message = "es obligatorio") Long idEspecialista, Boolean permitirCruce) {

    public boolean aceptaCruce() {
        return Boolean.TRUE.equals(permitirCruce);
    }
}
