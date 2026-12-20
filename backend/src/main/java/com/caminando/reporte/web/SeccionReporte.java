package com.caminando.reporte.web;

import java.util.List;
import java.util.Map;

/**
 * Una tabla dentro de un reporte (ADR-116): sus columnas, sus filas (un mapa
 * clave de columna a valor por fila) y, cuando corresponde, una fila de
 * totales con las mismas claves. {@code totales} solo trae las claves de las
 * columnas numericas o monetarias que se suman; quien la dibuja pinta
 * "Total" en la primera columna y deja en blanco las claves ausentes.
 * {@code textoVacio} se muestra en lugar de la tabla cuando {@code filas}
 * esta vacia.
 */
public record SeccionReporte(
        String clave,
        String titulo,
        List<ColumnaReporte> columnas,
        List<Map<String, Object>> filas,
        Map<String, Object> totales,
        String textoVacio) {}
