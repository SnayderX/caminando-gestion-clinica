package com.caminando.venta.web;

import com.caminando.pago.domain.MetodoPago;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

/**
 * Venta de productos (CU-21): sede, paciente opcional (puede comprar alguien
 * sin ficha), lineas de producto y cantidad, y el metodo con que ya se cobro
 * el total (RB-26). El precio no viene: es el del catalogo en ese momento.
 */
public record SolicitudRegistrarVenta(
        @NotNull(message = "es obligatoria") Long idSede,
        Long idPaciente,
        @NotEmpty(message = "necesita al menos un producto") List<@Valid LineaSolicitud> lineas,
        @NotNull(message = "es obligatorio") MetodoPago metodoPago) {

    public SolicitudRegistrarVenta {
        lineas = lineas == null ? List.of() : List.copyOf(lineas);
    }

    public record LineaSolicitud(
            @NotNull(message = "es obligatorio") Long idProducto,
            @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que cero") Integer cantidad) {}
}
