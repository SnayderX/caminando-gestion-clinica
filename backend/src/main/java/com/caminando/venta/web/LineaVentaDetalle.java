package com.caminando.venta.web;

import com.caminando.inventario.web.ProductoResumen;
import java.math.BigDecimal;

/** Una linea de la venta con el precio unitario congelado al venderla y su importe. */
public record LineaVentaDetalle(ProductoResumen producto, int cantidad, BigDecimal precioUnitario, BigDecimal importe) {}
