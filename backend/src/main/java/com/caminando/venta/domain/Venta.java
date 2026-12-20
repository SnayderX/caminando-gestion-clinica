package com.caminando.venta.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.paciente.domain.Paciente;
import com.caminando.pago.domain.Pago;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Venta de productos (RF-27, CU-21; ADR-097): en una sede, a un paciente o a
 * alguien sin ficha, con lineas a precio congelado y un pago que la cubre
 * entera. Es inmutable: se anula anulando su pago (que es quien lleva el
 * estado) y el stock vuelve.
 */
@Entity
@Table(name = "venta")
public class Venta extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id", updatable = false)
    private Paciente paciente;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pago_id", nullable = false, updatable = false)
    private Pago pago;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "venta_linea", joinColumns = @JoinColumn(name = "venta_id"))
    private List<LineaVenta> lineas = new ArrayList<>();

    @Column(name = "total", nullable = false, updatable = false)
    private BigDecimal total;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_id", nullable = false, updatable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_en", nullable = false, updatable = false)
    private Instant registradoEn;

    /**
     * La cita con cuya atencion se cobro (2026-12-16, V52): anular ese cobro
     * anula tambien esta venta. Solo el id, para que la venta no dependa del
     * modulo de citas. Nulo en las ventas de siempre.
     */
    @Column(name = "cita_id", updatable = false)
    private Long idCita;

    protected Venta() {
        // Requerido por JPA.
    }

    public Venta(
            Sede sede,
            Paciente paciente,
            Pago pago,
            List<LineaVenta> lineas,
            Usuario registradoPor,
            Instant registradoEn) {
        this.sede = sede;
        this.paciente = paciente;
        this.pago = pago;
        this.lineas.addAll(lineas);
        this.total = totalDe(lineas);
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
    }

    /** Suma de las lineas: lo que se cobra al comprador. */
    public static BigDecimal totalDe(List<LineaVenta> lineas) {
        return lineas.stream().map(LineaVenta::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Unida al cobro de la cita (2026-12-16). Solo al crearla. */
    public Venta cobradaConLaCita(Long idCita) {
        this.idCita = idCita;
        return this;
    }

    public Long getIdCita() {
        return idCita;
    }

    public boolean estaAnulada() {
        return pago.estaAnulado();
    }

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public Pago getPago() {
        return pago;
    }

    public List<LineaVenta> getLineas() {
        return lineas;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
    }

    public Instant getRegistradoEn() {
        return registradoEn;
    }
}
