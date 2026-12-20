package com.caminando.cita.domain;

/**
 * En que va el cobro de una cita (decisiones del equipo del 2026-09-13,
 * ADR-114). No se persiste: se deduce del pago de la cita y de si ya hay
 * algo que cobrar (atencion registrada, o procedimiento previsto de
 * Biomecanica que se cobra por adelantado).
 */
public enum EstadoCobro {
    /** Todavia no hay atencion y no es un anticipo de Biomecanica: nada que cobrar. */
    SIN_IMPORTE("Sin importe"),
    /** Hay importe y ningun pago vigente. */
    PENDIENTE_DE_COBRO("Pendiente de cobro"),
    /** Pago registrado y no anulado: cubre la atencion, se haya registrado antes o despues. */
    PAGADA("Pagada"),
    /** El ultimo pago se anulo; se puede cobrar de nuevo. */
    PAGO_ANULADO("Pago anulado");

    private final String etiqueta;

    EstadoCobro(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
