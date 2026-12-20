package com.caminando.historiaclinica.domain;

/** Lado explorado en la evaluacion podologica. */
public enum Pie {
    DERECHO("Derecho"),
    IZQUIERDO("Izquierdo");

    private final String etiqueta;

    Pie(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
