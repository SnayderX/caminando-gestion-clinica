package com.caminando.venta.mapper;

import com.caminando.inventario.web.ProductoResumen;
import com.caminando.paciente.mapper.PacienteMapper;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.sede.web.SedeResumen;
import com.caminando.venta.domain.LineaVenta;
import com.caminando.venta.domain.Venta;
import com.caminando.venta.web.LineaVentaDetalle;
import com.caminando.venta.web.VentaDetalle;
import com.caminando.venta.web.VentaResumen;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Traduccion entre la venta y los objetos de la API. */
@Component
public class VentaMapper {

    private final PacienteMapper pacientes;

    public VentaMapper(PacienteMapper pacientes) {
        this.pacientes = pacientes;
    }

    public VentaDetalle aDetalle(Venta venta) {
        return new VentaDetalle(
                venta.getId(),
                SedeResumen.desde(venta.getSede()),
                venta.getPaciente() == null ? null : pacientes.aResumen(venta.getPaciente()),
                aLineas(venta.getLineas()),
                venta.getTotal(),
                venta.getPago().getEstado(),
                PagoDetalle.desde(venta.getPago()),
                venta.getRegistradoPor().getNombreParaMostrar(),
                venta.getRegistradoEn());
    }

    public VentaResumen aResumen(Venta venta) {
        return new VentaResumen(
                venta.getId(),
                venta.getPaciente() == null ? null : pacientes.aResumen(venta.getPaciente()),
                venta.getLineas().size(),
                venta.getTotal(),
                venta.getPago().getMetodo(),
                venta.getPago().getEstado(),
                venta.getRegistradoPor().getNombreParaMostrar(),
                venta.getRegistradoEn());
    }

    /** Lineas por nombre de producto, para que la respuesta no dependa del orden de insercion. */
    private static List<LineaVentaDetalle> aLineas(List<LineaVenta> lineas) {
        return lineas.stream()
                .sorted(Comparator.comparing(linea -> linea.getProducto().getNombre()))
                .map(linea -> new LineaVentaDetalle(
                        ProductoResumen.desde(linea.getProducto()),
                        linea.getCantidad(),
                        linea.getPrecioUnitario(),
                        linea.importe()))
                .toList();
    }
}
