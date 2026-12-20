package com.caminando.reporte.web;

/**
 * Como debe leerse e imprimirse el valor de una columna o de un indicador de
 * reporte (ADR-116): la pantalla, el CSV y el PDF comparten esta unica
 * interpretacion en lugar de adivinarla por el tipo Java del valor.
 */
public enum TipoValor {
    TEXTO,
    NUMERO,
    MONEDA,
    FECHA,
    ETIQUETA
}
