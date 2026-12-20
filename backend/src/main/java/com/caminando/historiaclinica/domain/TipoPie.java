package com.caminando.historiaclinica.domain;

/** Tipo de pie de la ficha podologica aprobada en Fase 2 (ADR-097). */
public enum TipoPie {
    NORMAL("Normal"),
    PLANO("Plano"),
    CAVO("Cavo");

    private final String etiqueta;

    TipoPie(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
