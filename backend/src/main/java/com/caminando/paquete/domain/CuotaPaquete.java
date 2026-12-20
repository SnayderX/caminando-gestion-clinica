package com.caminando.paquete.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.pago.domain.Pago;
import jakarta.persistence.Column;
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
import java.time.LocalDate;

/**
 * Una cuota de un paquete del paciente (ADR-125): importe fijo y fecha de
 * vencimiento. Apunta a su ultimo pago, vigente o anulado, como la cita
 * (ADR-114): pagada es tener un pago vigente.
 */
@Entity
@Table(name = "cuota_paquete")
public class CuotaPaquete extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paquete_paciente_id", nullable = false, updatable = false)
    private PaquetePaciente paquete;

    @Column(name = "numero", nullable = false, updatable = false)
    private int numero;

    @Column(name = "importe", nullable = false, updatable = false)
    private BigDecimal importe;

    @Column(name = "vence_el", nullable = false)
    private LocalDate venceEl;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id")
    private Pago pago;

    protected CuotaPaquete() {
        // Requerido por JPA.
    }

    CuotaPaquete(PaquetePaciente paquete, int numero, BigDecimal importe, LocalDate venceEl) {
        this.paquete = paquete;
        this.numero = numero;
        this.importe = importe;
        this.venceEl = venceEl;
    }

    public boolean estaPagada() {
        return pago != null && !pago.estaAnulado();
    }

    public Long getId() {
        return id;
    }

    public PaquetePaciente getPaquete() {
        return paquete;
    }

    public int getNumero() {
        return numero;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public LocalDate getVenceEl() {
        return venceEl;
    }

    public Pago getPago() {
        return pago;
    }

    public void setPago(Pago pago) {
        this.pago = pago;
    }
}
