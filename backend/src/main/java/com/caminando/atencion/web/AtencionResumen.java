package com.caminando.atencion.web;

import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.fisioterapia.web.SesionResumen;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Atencion tal como aparece en la lista de la historia clinica (RB-18): a
 * diferencia de {@link AtencionDetalle}, que se consulta ya en el contexto de
 * una cita conocida, esta lleva la fecha de la cita, el especialista y el
 * motivo de la consulta (de la propia cita, no de la atencion), porque aqui
 * se muestran varias atenciones de citas distintas juntas.
 *
 * <p>{@code procedimientos} son solo los nombres; {@code proximaCitaDias} es
 * lo que Recepcion mira al agendar la siguiente cita del paciente; {@code
 * sesion} dice a que sesion del plan de Fisioterapia pertenece (RF-25);
 * {@code importeTotal} es el importe congelado de la cita (ADR-103).
 */
public record AtencionResumen(
        Long id,
        Long idCita,
        Instant fechaCita,
        EspecialistaResumen especialista,
        String motivo,
        List<String> procedimientos,
        String diagnostico,
        String observacion,
        Integer dolorInicio,
        Integer proximaCitaDias,
        SesionResumen sesion,
        BigDecimal importeTotal,
        Instant registradaEn) {}
