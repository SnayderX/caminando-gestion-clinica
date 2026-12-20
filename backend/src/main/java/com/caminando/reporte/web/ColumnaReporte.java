package com.caminando.reporte.web;

/** Una columna de una {@link SeccionReporte}: su clave (para leer la fila), su titulo y su tipo de valor. */
public record ColumnaReporte(String clave, String etiqueta, TipoValor tipo) {}
