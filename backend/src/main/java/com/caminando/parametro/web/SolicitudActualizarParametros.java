package com.caminando.parametro.web;

import jakarta.validation.constraints.NotNull;

/**
 * Nuevos valores del umbral de inasistencias (RF-13, ADR-112) y de los
 * dias de aviso de una cuota (ADR-125). Los rangos
 * admitidos los comprueba el servicio, que es quien conoce cada parametro.
 */
public record SolicitudActualizarParametros(
        @NotNull(message = "es obligatorio") Integer umbralInasistencias,
        @NotNull(message = "es obligatorio") Integer mesesInasistencias,
        @NotNull(message = "es obligatorio") Integer diasAvisoCuota) {}
