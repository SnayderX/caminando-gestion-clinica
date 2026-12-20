package com.caminando.inventario.web;

/**
 * Una fila de la pantalla de existencias de una sede (RF-26): el producto,
 * cuanto hay, su minimo y si esta por debajo (RB-30). La cantidad puede ser
 * negativa si se consumio sin stock.
 */
public record ExistenciaDetalle(ProductoResumen producto, int cantidad, int stockMinimo, boolean bajoMinimo) {}
