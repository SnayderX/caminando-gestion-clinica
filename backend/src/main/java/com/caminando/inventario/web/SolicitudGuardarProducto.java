package com.caminando.inventario.web;

import com.caminando.inventario.domain.UsoProducto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Alta o edicion de un producto (CU-20). Solo el Administrador. El precio de
 * venta es obligatorio si el producto se vende y sobra si es solo insumo
 * (ADR-104): los insumos de un tratamiento no se cobran. El servicio lo
 * comprueba porque depende del uso.
 */
public record SolicitudGuardarProducto(
        @NotBlank(message = "es obligatorio") @Size(max = 120, message = "supera los {max} caracteres") String nombre,
        @NotBlank(message = "es obligatoria") @Size(max = 30, message = "supera los {max} caracteres") String unidad,
        @NotNull(message = "es obligatorio") UsoProducto uso,
        @DecimalMin(value = "0", message = "no puede ser negativo")
                @Digits(integer = 8, fraction = 2, message = "admite hasta dos decimales")
                BigDecimal precioVenta) {

    public SolicitudGuardarProducto {
        nombre = limpiar(nombre);
        unidad = limpiar(unidad);
    }

    private static String limpiar(String valor) {
        if (valor == null) {
            return null;
        }
        String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado;
    }
}
