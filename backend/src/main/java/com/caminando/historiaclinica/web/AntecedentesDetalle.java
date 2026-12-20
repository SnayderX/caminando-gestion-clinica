package com.caminando.historiaclinica.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Bloque de antecedentes de la historia (Fase 2, ADR-097): listas fijas mas
 * texto libre por bloque, peso y estatura actuales (ADR-126), y quien lo
 * modifico por ultima vez.
 *
 * <p>{@code modificadoEn} y {@code modificadoPor} son nulos mientras nadie
 * haya tocado los antecedentes; el frontend lo muestra como "sin registrar".
 * El IMC no viaja: lo calcula el frontend a partir de peso y estatura.
 */
public record AntecedentesDetalle(
        List<CatalogoItem> condiciones,
        List<CatalogoItem> alergias,
        String alergiaOtra,
        String medicacionActual,
        String antecedentesOtros,
        String observaciones,
        BigDecimal peso,
        BigDecimal estatura,
        Instant modificadoEn,
        String modificadoPor) {}
