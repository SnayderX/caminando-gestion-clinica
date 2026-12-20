package com.caminando.caja.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cierre de la caja de una sede en un dia (RF-18, ADR-115): quien cierra
 * cuenta el efectivo y lo escribe; el sistema calcula lo esperado y la
 * diferencia. Las observaciones son opcionales.
 */
public record SolicitudCerrarCaja(
        @NotNull Long idSede,
        @NotNull LocalDate fecha,
        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal efectivoContado,
        @Size(max = 2000) String observaciones) {}
