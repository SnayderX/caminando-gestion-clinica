package com.caminando.pago.domain;

/**
 * Los dos estados que Fase 2 define para un pago (ADR-097): registrado o
 * anulado. El resto de estados sigue pendiente con el cliente.
 */
public enum EstadoPago {
    REGISTRADO("Registrado"),
    ANULADO("Anulado");

    private final String etiqueta;

    EstadoPago(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
