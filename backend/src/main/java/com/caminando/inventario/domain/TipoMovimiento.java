package com.caminando.inventario.domain;

/**
 * Por que cambio una existencia (Fase 2, ADR-097). Los tres primeros los
 * registra una persona; el traslado produce dos a la vez; el consumo lo
 * produce la atencion sola; la venta y su anulacion las produce la venta
 * (modulo 6).
 */
public enum TipoMovimiento {
    ENTRADA("Entrada", true),
    SALIDA("Salida", true),
    AJUSTE("Ajuste de inventario", true),
    TRASLADO_SALIDA("Traslado (salida)", false),
    TRASLADO_ENTRADA("Traslado (entrada)", false),
    CONSUMO_ATENCION("Consumo por atención", false),
    VENTA("Venta", false),
    ANULACION_VENTA("Anulación de venta", false);

    private final String etiqueta;
    private final boolean manual;

    TipoMovimiento(String etiqueta, boolean manual) {
        this.etiqueta = etiqueta;
        this.manual = manual;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** Si Recepcion o Administracion lo registran directamente en pantalla. */
    public boolean esManual() {
        return manual;
    }
}
