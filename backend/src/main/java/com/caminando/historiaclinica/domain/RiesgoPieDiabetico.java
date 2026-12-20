package com.caminando.historiaclinica.domain;

/** Riesgo de pie diabetico, ficha podologica de Fase 2 (ADR-097). */
public enum RiesgoPieDiabetico {
    NO_APLICA("No aplica"),
    BAJO("Bajo"),
    MODERADO("Moderado"),
    ALTO("Alto");

    private final String etiqueta;

    RiesgoPieDiabetico(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
