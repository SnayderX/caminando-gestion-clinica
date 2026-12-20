package com.caminando.procedimiento.web;

import com.caminando.inventario.web.InsumoSolicitud;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Alta o edicion de un procedimiento (CU-17). Solo el Administrador. La
 * duracion y el precio son opcionales: un procedimiento puede existir en el
 * catalogo antes de tener precio. Los {@code insumos} (RB-28) reemplazan la
 * lista entera en cada guardado; un producto repetido suma sus cantidades.
 */
public record SolicitudGuardarProcedimiento(
        @NotBlank(message = "es obligatorio") @Size(max = 120, message = "supera los {max} caracteres") String nombre,
        /** Al menos una (reunion del 2026-09-04, cambia RB-27): las especialidades que hacen el procedimiento. */
        @NotEmpty(message = "elige al menos una") List<Long> idsEspecialidades,
        @Positive(message = "debe ser mayor que cero") Integer duracionSugeridaMinutos,
        @DecimalMin(value = "0", message = "no puede ser negativo")
                @Digits(integer = 8, fraction = 2, message = "admite hasta dos decimales")
                BigDecimal precioReferencia,
        @Valid List<InsumoSolicitud> insumos) {

    public SolicitudGuardarProcedimiento {
        nombre = nombre == null ? null : nombre.trim();
        if (nombre != null && nombre.isEmpty()) {
            nombre = null;
        }
        insumos = insumos == null ? List.of() : List.copyOf(insumos);
    }
}
