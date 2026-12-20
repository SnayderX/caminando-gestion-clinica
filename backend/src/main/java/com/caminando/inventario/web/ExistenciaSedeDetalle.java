package com.caminando.inventario.web;

import com.caminando.sede.web.SedeResumen;

/** Cuanto hay de un producto en una sede y cual es su minimo alli (RB-29, RB-30). */
public record ExistenciaSedeDetalle(SedeResumen sede, int cantidad, int stockMinimo) {}
