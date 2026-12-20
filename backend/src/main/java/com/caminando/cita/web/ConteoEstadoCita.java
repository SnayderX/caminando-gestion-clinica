package com.caminando.cita.web;

import com.caminando.cita.domain.EstadoCita;

/** Cuantas citas del dia estan en un estado dado (RB-09), para el resumen de Inicio. */
public record ConteoEstadoCita(EstadoCita estado, long total) {}
