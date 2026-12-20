package com.caminando.reporte.web;

import java.time.Instant;
import java.util.List;

/**
 * Un reporte completo (RF-19, RF-20; ADR-116): lo que la pantalla, el CSV y
 * el PDF dibujan a partir del mismo calculo. {@code serie} y {@code
 * etiquetaSerie} quedan vacios/nulos en los reportes sin grafico.
 */
public record ReporteDetalle(
        String nombre,
        String titulo,
        String descripcion,
        FiltrosReporte filtros,
        List<IndicadorReporte> indicadores,
        String etiquetaSerie,
        List<PuntoSerie> serie,
        List<SeccionReporte> secciones,
        String generadoPor,
        Instant generadoEn) {}
