package com.caminando.historiaclinica.domain;

/** Sensibilidad con monofilamento por pie, ficha podologica de Fase 2 (ADR-097). */
public enum Sensibilidad {
    NORMAL("Normal"),
    DISMINUIDA("Disminuida"),
    AUSENTE("Ausente");

    private final String etiqueta;

    Sensibilidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
