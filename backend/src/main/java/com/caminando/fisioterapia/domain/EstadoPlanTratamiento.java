package com.caminando.fisioterapia.domain;

/**
 * Estados de un plan de tratamiento de Fisioterapia (Fase 2, ADR-097).
 * Enumeracion y no entidad, como los estados de la cita (ADR-030).
 */
public enum EstadoPlanTratamiento {

    /** En curso: recibe sesiones. Solo puede haber uno por paciente. */
    ACTIVO("Activo"),

    /** Alcanzo las sesiones previstas, o el especialista lo cerro como cumplido. */
    COMPLETADO("Completado"),

    /** Cerrado sin completar, con motivo. */
    ABANDONADO("Abandonado");

    private final String etiqueta;

    EstadoPlanTratamiento(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
