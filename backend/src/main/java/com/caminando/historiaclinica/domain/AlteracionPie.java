package com.caminando.historiaclinica.domain;

/** Alteraciones observables por pie, lista aprobada en Fase 2 (ADR-097). Lo demas va en texto libre. */
public enum AlteracionPie {
    HALLUX_VALGUS("Hallux valgus"),
    DEDOS_GARRA_MARTILLO("Dedos en garra o martillo"),
    ONICOCRIPTOSIS("Onicocriptosis"),
    HIPERQUERATOSIS_HELOMAS("Hiperqueratosis o helomas"),
    ONICOMICOSIS("Onicomicosis"),
    VERRUGAS("Verrugas"),
    GRIETAS_FISURAS("Grietas o fisuras");

    private final String etiqueta;

    AlteracionPie(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
