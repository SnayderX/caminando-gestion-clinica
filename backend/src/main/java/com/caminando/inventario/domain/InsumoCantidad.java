package com.caminando.inventario.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Un producto y una cantidad (RB-28): lo que un procedimiento declara que
 * consume ({@code procedimiento_insumo}) y lo que una atencion consumio de
 * verdad ({@code atencion_insumo}). Es un valor: no tiene identidad fuera de
 * quien lo contiene.
 */
@Embeddable
public class InsumoCantidad {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    protected InsumoCantidad() {
        // Requerido por JPA.
    }

    public InsumoCantidad(Producto producto, int cantidad) {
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
