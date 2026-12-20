package com.caminando.atencion.web;

import com.caminando.documento.web.DocumentoClinicoResumen;
import com.caminando.fisioterapia.web.SesionResumen;
import com.caminando.inventario.web.InsumoDetalle;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Atencion tal como la muestra la pantalla de la cita (ADR-097).
 *
 * <p>{@code registradaPor} es quien la cargo en el sistema (puede no ser el
 * especialista de la cita, ADR-094); nula en atenciones anteriores a Fase 2.
 * {@code modificadaEn}/{@code modificadaPor} son nulas hasta la primera
 * correccion. {@code editablePorUsuarioActual} adelanta la regla RB-32 para
 * que la pantalla no ofrezca un boton que el backend va a rechazar; el
 * backend la aplica igual. {@code sesion} es la sesion del plan de
 * tratamiento de Fisioterapia a la que pertenece (RF-25), nula en el resto.
 *
 * <p>{@code importeTotal} (ADR-103) es la suma de los precios congelados de
 * los procedimientos al registrarla: lo que la cita cuesta y lo que leera el
 * reporte. Los insumos consumidos no se cobran (ADR-104).
 */
public record AtencionDetalle(
        Long id,
        Long idCita,
        String observacion,
        String diagnostico,
        String indicaciones,
        Integer dolorInicio,
        Integer proximaCitaDias,
        List<ProcedimientoRealizadoDetalle> procedimientos,
        List<DocumentoClinicoResumen> fotos,
        SesionResumen sesion,
        List<InsumoDetalle> insumos,
        BigDecimal importeTotal,
        Instant registradaEn,
        String registradaPor,
        Instant modificadaEn,
        String modificadaPor,
        boolean editablePorUsuarioActual) {}
