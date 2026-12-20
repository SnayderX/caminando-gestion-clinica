package com.caminando.inventario.web;

/** Los dos movimientos que produce un traslado (RB-29). */
public record TrasladoDetalle(MovimientoDetalle salida, MovimientoDetalle entrada) {}
