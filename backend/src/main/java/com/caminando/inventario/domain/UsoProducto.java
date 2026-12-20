package com.caminando.inventario.domain;

/**
 * Para que sirve un producto (Fase 2, ADR-097): lo consume la atencion, lo
 * compra el paciente, o ambas cosas. Decide si exige precio de venta y si la
 * atencion puede consumirlo.
 */
public enum UsoProducto {
    INSUMO("Insumo"),
    VENTA("Venta"),
    AMBOS("Insumo y venta");

    private final String etiqueta;

    UsoProducto(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public boolean seVende() {
        return this != INSUMO;
    }

    public boolean esInsumo() {
        return this != VENTA;
    }
}
