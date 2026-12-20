package com.caminando.paquete.domain;

/** Situacion de un paquete del paciente (ADR-125). */
public enum EstadoPaquete {
    /** Le quedan sesiones: las atenciones de su procedimiento las consumen. */
    ACTIVO("Activo"),
    /** Gasto todas sus sesiones. Si una correccion de atencion libera una, vuelve a Activo. */
    COMPLETADO("Completado"),
    /** El paciente lo dejo; no consume mas sesiones y las cuotas pendientes se siguen debiendo. */
    ABANDONADO("Abandonado");

    private final String etiqueta;

    EstadoPaquete(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
