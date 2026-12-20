package com.caminando.historiaclinica.web;

import java.util.List;

/**
 * Listas fijas de la historia clinica (Fase 2, ADR-097), para los
 * formularios de antecedentes y de evaluacion inicial. Las dos primeras
 * salen de tablas sembradas; el resto son enumeraciones del codigo con su
 * etiqueta, expuestas aqui para que el frontend no las duplique.
 */
public record CatalogoHistoriaClinica(
        List<CatalogoItem> condiciones,
        List<CatalogoItem> alergias,
        List<CatalogoItem> tiposDePie,
        List<CatalogoItem> alteraciones,
        List<CatalogoItem> riesgosPieDiabetico,
        List<CatalogoItem> estadosPulsos,
        List<CatalogoItem> sensibilidades) {}
