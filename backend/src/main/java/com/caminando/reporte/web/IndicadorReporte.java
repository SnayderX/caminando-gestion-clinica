package com.caminando.reporte.web;

/** Una cifra destacada arriba del reporte (ADR-116): su etiqueta, su valor y, opcionalmente, un detalle en texto libre. */
public record IndicadorReporte(String etiqueta, Object valor, TipoValor tipo, String detalle) {}
