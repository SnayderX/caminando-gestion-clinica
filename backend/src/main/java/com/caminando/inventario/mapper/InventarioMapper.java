package com.caminando.inventario.mapper;

import com.caminando.inventario.domain.InsumoCantidad;
import com.caminando.inventario.domain.InsumoConsumido;
import com.caminando.inventario.domain.MovimientoInventario;
import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.web.ExistenciaSedeDetalle;
import com.caminando.inventario.web.InsumoDetalle;
import com.caminando.inventario.web.MovimientoDetalle;
import com.caminando.inventario.web.ProductoDetalle;
import com.caminando.inventario.web.ProductoResumen;
import com.caminando.sede.web.SedeResumen;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre las entidades del inventario y los objetos de la API. */
@Component
public class InventarioMapper {

    /** @param existencias una por sede, en el orden de las sedes; nunca nula */
    public ProductoDetalle aDetalle(Producto producto, List<ExistenciaSedeDetalle> existencias) {
        return new ProductoDetalle(
                producto.getId(),
                producto.getNombre(),
                producto.getUnidad(),
                producto.getUso(),
                producto.getPrecioVenta(),
                producto.isActivo(),
                existencias);
    }

    public MovimientoDetalle aDetalle(MovimientoInventario movimiento) {
        return new MovimientoDetalle(
                movimiento.getId(),
                ProductoResumen.desde(movimiento.getProducto()),
                SedeResumen.desde(movimiento.getSede()),
                movimiento.getTipo(),
                movimiento.getCantidad(),
                movimiento.getCantidadResultante(),
                movimiento.getMotivo(),
                movimiento.getRegistradoPor().getNombreParaMostrar(),
                movimiento.getRegistradoEn(),
                movimiento.getAtencion() == null ? null : movimiento.getAtencion().getCita().getId(),
                movimiento.getVenta() == null ? null : movimiento.getVenta().getId(),
                movimiento.getSedeContraparte() == null ? null : SedeResumen.desde(movimiento.getSedeContraparte()));
    }

    /** Insumos de un procedimiento, por nombre de producto para que la respuesta no dependa del orden de insercion. */
    public List<InsumoDetalle> aInsumos(List<InsumoCantidad> insumos) {
        return insumos.stream()
                .sorted(Comparator.comparing(insumo -> insumo.getProducto().getNombre()))
                .map(insumo -> new InsumoDetalle(ProductoResumen.desde(insumo.getProducto()), insumo.getCantidad()))
                .toList();
    }

    /** Insumos consumidos por una atencion (RB-28); sin precio, no se cobran (ADR-104). */
    public List<InsumoDetalle> aInsumosConsumidos(List<InsumoConsumido> insumos) {
        return insumos.stream()
                .sorted(Comparator.comparing(insumo -> insumo.getProducto().getNombre()))
                .map(insumo -> new InsumoDetalle(ProductoResumen.desde(insumo.getProducto()), insumo.getCantidad()))
                .toList();
    }
}
