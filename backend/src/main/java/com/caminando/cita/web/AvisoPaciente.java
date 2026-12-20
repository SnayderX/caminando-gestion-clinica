package com.caminando.cita.web;

import com.caminando.paciente.web.PacienteResumen;

/**
 * Un aviso sobre un paciente con cita hoy en la sede (RB-13).
 *
 * <p>{@code cantidad} son las inasistencias contadas para {@code
 * INASISTENCIAS_RECURRENTES}; va nula en {@code SIN_DOCUMENTOS}, que no
 * necesita una cifra.
 */
public record AvisoPaciente(PacienteResumen paciente, TipoAviso tipo, Integer cantidad) {}
