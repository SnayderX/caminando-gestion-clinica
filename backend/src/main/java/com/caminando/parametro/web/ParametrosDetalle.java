package com.caminando.parametro.web;

import java.time.Instant;

/**
 * Parametros vigentes (RF-13, ADR-112) y quien los cambio por ultima vez.
 *
 * <p>{@code actualizadoPor} y {@code actualizadoEn} son nulos mientras nadie
 * haya tocado los valores sembrados; el frontend lo muestra como "valores
 * iniciales".
 */
public record ParametrosDetalle(
        int umbralInasistencias,
        int mesesInasistencias,
        int diasAvisoCuota,
        String actualizadoPor,
        Instant actualizadoEn) {}
