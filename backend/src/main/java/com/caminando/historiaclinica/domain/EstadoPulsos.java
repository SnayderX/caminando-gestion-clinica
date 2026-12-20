package com.caminando.historiaclinica.domain;

/** Pulsos pedios por pie, ficha podologica de Fase 2 (ADR-097). */
public enum EstadoPulsos {
    PRESENTES("Presentes"),
    DISMINUIDOS("Disminuidos"),
    AUSENTES("Ausentes");

    private final String etiqueta;

    EstadoPulsos(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
