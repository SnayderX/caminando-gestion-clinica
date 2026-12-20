package com.caminando.inventario.web;

/** Un producto por debajo de su minimo en la sede (RB-30), para el panel de avisos. */
public record AvisoStock(ProductoResumen producto, int cantidad, int stockMinimo) {}
