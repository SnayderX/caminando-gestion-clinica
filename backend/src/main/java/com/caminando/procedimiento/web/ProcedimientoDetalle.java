package com.caminando.procedimiento.web;

import com.caminando.especialista.web.EspecialidadResumen;
import com.caminando.inventario.web.InsumoDetalle;
import java.math.BigDecimal;
import java.util.List;

/**
 * Procedimiento del catalogo tal como lo listan la gestion del Administrador
 * y el formulario de atencion (RF-23). {@code precioReferencia} es en soles
 * (RB-31); ambos numeros son nulos si no se definieron. {@code insumos} son
 * los que consume (RB-28), con los que la atencion propone el consumo.
 */
public record ProcedimientoDetalle(
        Long id,
        String nombre,
        /** Las especialidades que lo hacen, al menos una (reunion del 2026-09-04, cambia RB-27). */
        List<EspecialidadResumen> especialidades,
        Integer duracionSugeridaMinutos,
        BigDecimal precioReferencia,
        boolean activo,
        List<InsumoDetalle> insumos) {}
