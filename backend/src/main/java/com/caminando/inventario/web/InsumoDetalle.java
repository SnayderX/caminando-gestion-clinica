package com.caminando.inventario.web;

/**
 * Un insumo con su cantidad, tal como lo muestran el procedimiento y la
 * atencion (RB-28). Sin precio: los insumos son costo del tratamiento y no
 * se cobran al paciente (ADR-104).
 */
public record InsumoDetalle(ProductoResumen producto, int cantidad) {}
