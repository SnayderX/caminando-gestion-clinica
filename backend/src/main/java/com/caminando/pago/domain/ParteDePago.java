package com.caminando.pago.domain;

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
import java.math.BigDecimal;

/**
 * Lo que se cobro de un pago con un metodo (decision del 2026-12-10). Un pago
 * con un solo metodo tiene una parte por todo su monto; uno dividido, una por
 * metodo. Las partes suman el monto del pago y no cambian despues.
 */
@Entity
@Table(name = "pago_parte")
public class ParteDePago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pago_id", nullable = false, updatable = false)
    private Pago pago;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo", nullable = false, updatable = false)
    private MetodoPago metodo;

    @Column(name = "monto", nullable = false, updatable = false)
    private BigDecimal monto;

    protected ParteDePago() {
        // Requerido por JPA.
    }

    ParteDePago(Pago pago, MetodoPago metodo, BigDecimal monto) {
        this.pago = pago;
        this.metodo = metodo;
        this.monto = monto;
    }

    public Long getId() {
        return id;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    /** Metodo y monto de una parte, antes de que exista el pago. */
    /**
     * Una parte del pago. {@code repartida}: sale de repartir lo que escribio
     * Recepcion entre la atencion y los productos de un mismo cobro
     * (2026-12-16); la regla de S/ 1.00 en decimos ya se aplico a lo escrito,
     * no a sus trozos.
     */
    public record Datos(MetodoPago metodo, BigDecimal monto, boolean repartida) {

        public Datos(MetodoPago metodo, BigDecimal monto) {
            this(metodo, monto, false);
        }
    }
}
