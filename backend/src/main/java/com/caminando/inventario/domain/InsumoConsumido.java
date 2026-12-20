package com.caminando.inventario.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Lo que una atencion consumio de verdad de un producto ({@code
 * atencion_insumo}, RB-28). Es costo del tratamiento, no se cobra al
 * paciente (ADR-104): por eso no lleva precio.
 */
@Embeddable
public class InsumoConsumido {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    protected InsumoConsumido() {
        // Requerido por JPA.
    }

    public InsumoConsumido(Producto producto, int cantidad) {
        this.producto = producto;
        this.cantidad = cantidad;
    }

    public Producto getProducto() {
        return producto;
    }

    public int getCantidad() {
        return cantidad;
    }
}
