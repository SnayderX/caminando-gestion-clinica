package com.caminando.reporte.web;

import com.caminando.sede.web.SedeResumen;
import java.time.LocalDate;
import java.util.List;

/**
 * Con que se genero el reporte (ADR-116): las sedes en su alcance (una si se
 * pidio {@code idSede}, todas las del usuario si no), el rango de fechas y,
 * si aplica, el especialista elegido.
 */
public record FiltrosReporte(List<SedeResumen> sedes, LocalDate desde, LocalDate hasta, String especialista) {}
