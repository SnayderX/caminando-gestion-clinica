package com.caminando.cita.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Correr un bloque de citas (reunion con el cliente del 2026-10-08, ADR-124):
 * las citas Disponibles y Pendientes del especialista en la sede, desde
 * {@code desde} hasta el final de ese dia, se mueven {@code minutos} (negativo
 * hacia atras). Todas o ninguna. El motivo es opcional (2026-12-14).
 */
public record SolicitudCorrerCitas(
        @NotNull(message = "es obligatoria") Long idSede,
        @NotNull(message = "es obligatorio") Long idEspecialista,
        @NotNull(message = "es obligatoria") Instant desde,
        @NotNull(message = "es obligatorio") Integer minutos,
        @Size(max = 2000, message = "supera los {max} caracteres") String motivo,
        /**
         * Correrlas aunque alguna se cruce con otra cita del especialista (pedido de
         * la clinica del 2026-12-15): Recepcion lo confirma tras el aviso.
         * Nulo o falso: el cruce se rechaza con {@code citas_del_bloque_superpuestas}.
         */
        Boolean permitirCruce) {

    public boolean aceptaCruce() {
        return Boolean.TRUE.equals(permitirCruce);
    }

    public SolicitudCorrerCitas {
        motivo = motivo == null || motivo.isBlank() ? null : motivo.trim();
    }

    @AssertTrue(message = "debe ser distinto de cero")
    public boolean isMinutosDistintoDeCero() {
        return minutos == null || minutos != 0;
    }
}
