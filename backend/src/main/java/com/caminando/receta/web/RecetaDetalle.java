package com.caminando.receta.web;

import com.caminando.especialista.web.EspecialistaResumen;
import java.time.Instant;
import java.util.List;

/**
 * Receta emitida tal como la muestra el detalle de la cita (RF-16). El PDF
 * se descarga por la ruta de documentos de la historia con {@code idPaciente}
 * e {@code idDocumento}. {@code especialista} es quien la firma (el de la
 * cita); {@code emitidaPor}, quien la cargo en el sistema.
 */
public record RecetaDetalle(
        Long id,
        Long idCita,
        Long idPaciente,
        Long idDocumento,
        String nombreArchivo,
        EspecialistaResumen especialista,
        List<LineaRecetaDetalle> lineas,
        String indicaciones,
        String recomendaciones,
        Instant emitidaEn,
        String emitidaPor) {}
