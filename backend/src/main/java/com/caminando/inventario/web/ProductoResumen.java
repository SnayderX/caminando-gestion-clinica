package com.caminando.inventario.web;

import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.domain.UsoProducto;
import java.math.BigDecimal;

/**
 * Producto tal como aparece en listados y dentro de otras respuestas
 * (existencias, movimientos, insumos). {@code precioVenta} es en soles
 * (RB-31), unico para todas las sedes, y nulo si no se vende (ADR-104).
 */
public record ProductoResumen(
        Long id, String nombre, String unidad, UsoProducto uso, BigDecimal precioVenta, boolean activo) {

    public static ProductoResumen desde(Producto producto) {
        return new ProductoResumen(
                producto.getId(),
                producto.getNombre(),
                producto.getUnidad(),
                producto.getUso(),
                producto.getPrecioVenta(),
                producto.isActivo());
    }
}
