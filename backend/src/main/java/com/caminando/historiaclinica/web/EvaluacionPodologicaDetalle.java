package com.caminando.historiaclinica.web;

import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Ficha de evaluacion inicial podologica tal como la muestra y edita la
 * pantalla (Fase 2, ADR-097). Los valores cerrados viajan como codigo; sus
 * etiquetas vienen del catalogo ({@code CatalogoHistoriaClinica}) para que el
 * texto viva en un solo sitio.
 */
public record EvaluacionPodologicaDetalle(
        Long id,
        LocalDate fecha,
        EspecialistaResumen especialista,
        String motivoConsulta,
        String calzadoHabitual,
        String actividad,
        PieDetalle derecho,
        PieDetalle izquierdo,
        String riesgoPieDiabetico,
        String pielUnas,
        String marcha,
        String diagnosticoInicial,
        String planInicial,
        Instant actualizadoEn) {

    /** Lo explorado en un pie. */
    public record PieDetalle(
            String tipoPie,
            List<String> alteraciones,
            String alteracionOtra,
            String pulsos,
            String sensibilidad) {}
}
