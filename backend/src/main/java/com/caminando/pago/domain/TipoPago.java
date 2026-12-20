package com.caminando.pago.domain;

/**
 * Que cobra un pago (decisiones del equipo del 2026-09-13, ADR-114). La caja
 * y los reportes agrupan por este tipo; el concepto legible es aparte.
 */
public enum TipoPago {
    /** Venta de productos (ADR-105). */
    VENTA("Venta"),
    /** Importe congelado de la atencion de una cita (ADR-103). */
    ATENCION("Atención"),
    /** Cita con procedimiento previsto de Biomecanica cobrada entera al agendarla. */
    ANTICIPO("Anticipo"),
    /** Cuota de un paquete de procedimientos (reunion del 2026-10-08, ADR-125). */
    CUOTA("Cuota");

    private final String etiqueta;

    TipoPago(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
