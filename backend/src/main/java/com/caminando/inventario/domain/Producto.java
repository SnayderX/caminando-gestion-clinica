package com.caminando.inventario.domain;

import com.caminando.common.domain.EntidadAuditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Producto del inventario (Fase 2, RF-26; ADR-097, ADR-102). Lo gestiona el
 * Administrador y no se elimina: se desactiva, porque los movimientos y las
 * atenciones pasadas lo referencian. El precio de venta es en soles y unico
 * para todas las sedes (RB-31); solo tiene sentido si se vende. Las
 * existencias son por sede, en {@link Existencia}.
 */
@Entity
@Table(name = "producto")
public class Producto extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true)
    private String nombre;

    /** Unidad en la que se cuenta: unidad, par, caja, frasco... Texto corto, no catalogo. */
    @Column(name = "unidad", nullable = false)
    private String unidad;

    @Enumerated(EnumType.STRING)
    @Column(name = "uso", nullable = false)
    private UsoProducto uso;

    /** En soles, unico para todas las sedes (RB-31); solo si se vende. Los insumos no se cobran (ADR-104). */
    @Column(name = "precio_venta")
    private BigDecimal precioVenta;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    protected Producto() {
        // Requerido por JPA.
    }

    public Producto(String nombre, String unidad, UsoProducto uso) {
        this.nombre = nombre;
        this.unidad = unidad;
        this.uso = uso;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getUnidad() {
        return unidad;
    }

    public void setUnidad(String unidad) {
        this.unidad = unidad;
    }

    public UsoProducto getUso() {
        return uso;
    }

    public void setUso(UsoProducto uso) {
        this.uso = uso;
    }

    public BigDecimal getPrecioVenta() {
        return precioVenta;
    }

    public void setPrecioVenta(BigDecimal precioVenta) {
        this.precioVenta = precioVenta;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
