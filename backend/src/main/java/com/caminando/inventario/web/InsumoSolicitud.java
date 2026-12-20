package com.caminando.inventario.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Un producto y una cantidad (RB-28), tal como los declara un procedimiento o los consume una atencion. */
public record InsumoSolicitud(
        @NotNull(message = "es obligatorio") Long idProducto,
        @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que cero") Integer cantidad) {}
