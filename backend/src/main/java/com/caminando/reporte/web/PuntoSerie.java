package com.caminando.reporte.web;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un punto del grafico por dia del reporte (ADR-116); un punto por cada dia del rango, aunque valga cero. */
public record PuntoSerie(LocalDate fecha, BigDecimal valor) {}
