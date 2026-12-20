package com.caminando.inventario.web;

import com.caminando.inventario.domain.TipoMovimiento;
import com.caminando.sede.web.SedeResumen;
import java.time.Instant;

/**
 * Un movimiento del historial (RF-26): {@code cantidad} lleva signo y
 * {@code cantidadResultante} es lo que quedo. {@code idCita} apunta a la
 * cita cuya atencion lo consumio; {@code idVenta}, a la venta que lo
 * desconto o cuya anulacion lo devolvio; {@code sedeContraparte}, a la otra
 * sede de un traslado. Nulos en el resto.
 */
public record MovimientoDetalle(
        Long id,
        ProductoResumen producto,
        SedeResumen sede,
        TipoMovimiento tipo,
        int cantidad,
        int cantidadResultante,
        String motivo,
        String registradoPor,
        Instant registradoEn,
        Long idCita,
        Long idVenta,
        SedeResumen sedeContraparte) {}
