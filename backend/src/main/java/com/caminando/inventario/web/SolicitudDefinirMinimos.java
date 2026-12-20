package com.caminando.inventario.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Stock minimo de un producto en una o varias sedes (RB-30). Solo el Administrador. */
public record SolicitudDefinirMinimos(@Valid List<MinimoSolicitud> minimos) {

    public SolicitudDefinirMinimos {
        minimos = minimos == null ? List.of() : List.copyOf(minimos);
    }

    public record MinimoSolicitud(
            @NotNull(message = "es obligatoria") Long idSede,
            @NotNull(message = "es obligatorio") @Min(value = 0, message = "no puede ser negativo") Integer stockMinimo) {}
}
