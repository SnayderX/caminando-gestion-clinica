package com.caminando.fisioterapia.web;

import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Ficha de evaluacion fisioterapeutica inicial tal como la muestra y edita la
 * pantalla (Fase 2, ADR-097; RF-25). Viaja dentro de la historia clinica.
 */
public record EvaluacionFisioterapeuticaDetalle(
        Long id,
        LocalDate fecha,
        EspecialistaResumen especialista,
        String motivo,
        String zonaAfectada,
        String inicioEvolucion,
        Integer dolor,
        String rangoMovimiento,
        String fuerzaMuscular,
        String pruebasFuncionales,
        String objetivo,
        Integer sesionesPrevistas,
        Instant actualizadoEn) {}
