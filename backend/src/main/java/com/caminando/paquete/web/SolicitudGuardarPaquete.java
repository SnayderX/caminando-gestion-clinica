package com.caminando.paquete.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

/**
 * Alta o edicion de un paquete del catalogo (ADR-125). {@code activo} solo se
 * lee al editar: un paquete nace activo. Cambiarlo no toca los paquetes ya
 * asignados, que congelaron sus valores.
 */
public record SolicitudGuardarPaquete(
        @NotBlank(message = "es obligatorio") @Size(max = 120, message = "supera los {max} caracteres") String nombre,
        /** Uno o varios, cada uno con sus sesiones (decision del 2026-12-10). */
        @NotEmpty(message = "indica al menos un procedimiento")
                @Size(max = 10, message = "admite hasta {max} procedimientos")
                List<@NotNull(message = "es obligatorio") @Valid Incluido> procedimientos,
        @NotNull(message = "es obligatorio") @DecimalMin(value = "0.01", message = "debe ser mayor que cero")
                BigDecimal precio,
        @NotNull(message = "es obligatorio") @Min(value = 1, message = "debe ser al menos {value}")
                @Max(value = 36, message = "no puede superar {value}") Integer numeroCuotas,
        Boolean activo) {

    public SolicitudGuardarPaquete {
        nombre = nombre == null ? null : nombre.trim();
    }

    /** Un procedimiento del paquete y cuantas sesiones trae. */
    public record Incluido(
            @NotNull(message = "es obligatorio") Long idProcedimiento,
            @NotNull(message = "es obligatorio") @Min(value = 1, message = "debe ser al menos {value}")
                    @Max(value = 100, message = "no puede superar {value}") Integer sesiones) {}
}
