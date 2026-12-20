package com.caminando.inventario.domain;

import com.caminando.atencion.domain.Atencion;
import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import com.caminando.venta.domain.Venta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Un cambio de existencias (RF-26; ADR-102): cuanto ({@code cantidad}, con
 * signo), cuanto quedo, por que, quien y cuando. Es inmutable: un error se
 * corrige con otro movimiento, nunca editando este. {@code atencion} apunta
 * al consumo que lo produjo; {@code venta}, a la venta que lo desconto o
 * cuya anulacion lo devolvio; {@code sedeContraparte}, a la otra sede de un
 * traslado.
 */
@Entity
@Table(name = "movimiento_inventario")
public class MovimientoInventario extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, updatable = false)
    private TipoMovimiento tipo;

    @Column(name = "cantidad", nullable = false, updatable = false)
    private int cantidad;

    @Column(name = "cantidad_resultante", nullable = false, updatable = false)
    private int cantidadResultante;

    @Column(name = "motivo", updatable = false)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_id", nullable = false, updatable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_en", nullable = false, updatable = false)
    private Instant registradoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "atencion_id", updatable = false)
    private Atencion atencion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", updatable = false)
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sede_contraparte_id", updatable = false)
    private Sede sedeContraparte;

    protected MovimientoInventario() {
        // Requerido por JPA.
    }

    public MovimientoInventario(
            Existencia existencia,
            TipoMovimiento tipo,
            int cantidad,
            int cantidadResultante,
            String motivo,
            Usuario registradoPor,
            Instant registradoEn) {
        this.producto = existencia.getProducto();
        this.sede = existencia.getSede();
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.cantidadResultante = cantidadResultante;
        this.motivo = motivo;
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
    }

    public void vincularAtencion(Atencion atencion) {
        this.atencion = atencion;
    }

    public void vincularVenta(Venta venta) {
        this.venta = venta;
    }

    public void vincularSedeContraparte(Sede sedeContraparte) {
        this.sedeContraparte = sedeContraparte;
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

    public TipoMovimiento getTipo() {
        return tipo;
    }

    public int getCantidad() {
        return cantidad;
    }

    public int getCantidadResultante() {
        return cantidadResultante;
    }

    public String getMotivo() {
        return motivo;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
    }

    public Instant getRegistradoEn() {
        return registradoEn;
    }

    public Atencion getAtencion() {
        return atencion;
    }

    public Venta getVenta() {
        return venta;
    }

    public Sede getSedeContraparte() {
        return sedeContraparte;
    }
}
