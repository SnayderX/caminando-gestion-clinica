package com.caminando.receta.web;

/** Una linea de la receta tal como se muestra; los campos vacios viajan nulos. */
public record LineaRecetaDetalle(
        String medicamento,
        String dosis,
        String frecuencia,
        String duracion,
        /** Producto de venta (decision del 2026-12-10); nulo si la linea es texto libre. */
        Long idProducto,
        Integer cantidad) {}
