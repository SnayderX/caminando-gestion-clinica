package com.caminando.fisioterapia.web;

import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Plan de tratamiento tal como lo muestra la ficha del paciente (RF-25). El
 * {@code estado} viaja como codigo ({@code ACTIVO}, {@code COMPLETADO},
 * {@code ABANDONADO}); {@code motivoCierre}, {@code cerradoEn} y {@code
 * cerradoPor} son nulos mientras esta activo. Las {@code sesiones} van por
 * numero ascendente, con el dolor de cada una para la curva.
 */
public record PlanTratamientoDetalle(
        Long id,
        EspecialistaResumen especialista,
        String objetivo,
        int sesionesPrevistas,
        int sesionesRealizadas,
        LocalDate fechaInicio,
        String estado,
        String motivoCierre,
        Instant cerradoEn,
        String cerradoPor,
        List<SesionDetalle> sesiones,
        Instant abiertoEn) {}
