package com.caminando.audit.web;

import java.time.Instant;

/**
 * Una accion del registro de auditoria tal como la lee la pantalla (RF-22,
 * CU-20). Es el registro entero: no hay detalle aparte porque el registro ya
 * es plano (ADR-082).
 */
public record RegistroAuditoriaResumen(
        Long id,
        Instant ocurridoEn,
        String identificadorAcceso,
        String accion,
        String tipoRecurso,
        Long idRecurso,
        String detalle) {}
