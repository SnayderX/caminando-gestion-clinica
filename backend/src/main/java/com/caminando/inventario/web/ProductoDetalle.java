package com.caminando.inventario.web;

import com.caminando.inventario.domain.UsoProducto;
import java.math.BigDecimal;
import java.util.List;

/**
 * Producto con sus existencias y minimos en todas las sedes, para la ficha
 * del Administrador (RF-26). {@code existencias} trae una fila por sede,
 * en cero si el producto nunca se movio alli.
 */
public record ProductoDetalle(
        Long id,
        String nombre,
        String unidad,
        UsoProducto uso,
        BigDecimal precioVenta,
        boolean activo,
        List<ExistenciaSedeDetalle> existencias) {}
