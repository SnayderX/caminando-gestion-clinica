package com.caminando.inventario.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Existencias de un producto en una sede (RB-29) con su stock minimo (RB-30).
 *
 * <p>La cantidad solo cambia a traves de un {@link MovimientoInventario}:
 * {@link #aplicar} es el unico camino, y admite quedar en negativo porque un
 * consumo sin stock suficiente se registra igual (Fase 2, punto C). Por
 * debajo del minimo el producto aparece en los avisos de la sede.
 */
@Entity
@Table(name = "existencia")
public class Existencia extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @Column(name = "cantidad", nullable = false)
    private int cantidad;

    @Column(name = "stock_minimo", nullable = false)
    private int stockMinimo;

    protected Existencia() {
        // Requerido por JPA.
    }

    public Existencia(Producto producto, Sede sede) {
        this.producto = producto;
        this.sede = sede;
    }

    /** Suma (o resta, si es negativo) a las existencias y devuelve la cantidad resultante. */
    public int aplicar(int delta) {
        this.cantidad += delta;
        return this.cantidad;
    }

    public boolean estaBajoMinimo() {
        return cantidad < stockMinimo;
    }

    public Long getId() {
        return id;
    }

    public Producto getProducto() {
        return producto;
    }

    public Sede getSede() {
        return sede;
    }

    public int getCantidad() {
        return cantidad;
    }

    public int getStockMinimo() {
        return stockMinimo;
    }

    public void setStockMinimo(int stockMinimo) {
        this.stockMinimo = stockMinimo;
    }
}
