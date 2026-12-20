package com.caminando.pago.domain;

/**
 * Metodos de pago aprobados (RB-26, ADR-043). Todos se registran en el
 * sistema despues de cobrados fuera de el; ninguno se procesa online.
 */
public enum MetodoPago {
    YAPE("Yape"),
    PLIN("Plin"),
    TRANSFERENCIA("Transferencia"),
    TARJETA_CREDITO("Tarjeta de crédito"),
    TARJETA_DEBITO("Tarjeta de débito"),
    EFECTIVO("Efectivo");

    private final String etiqueta;

    MetodoPago(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
