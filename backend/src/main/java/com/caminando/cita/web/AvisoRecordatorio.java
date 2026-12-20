package com.caminando.cita.web;

import com.caminando.paciente.web.PacienteResumen;
import java.time.LocalDate;

/** Recordatorio sin hacer cuya fecha ya llego, de un paciente de la sede (ADR-125). */
public record AvisoRecordatorio(Long id, PacienteResumen paciente, LocalDate fecha, String texto) {}
