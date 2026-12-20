package com.caminando.historialanterior.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Immutable;

/**
 * Lo que se cobro en una visita del sistema anterior (ADR-129): la descripcion
 * tal como estaba, no un procedimiento del catalogo de Caminando.
 */
@Entity
@Immutable
@Table(name = "historial_anterior_servicio")
public class ServicioVisitaAnterior {

    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "historial_anterior_id", nullable = false)
    private VisitaAnterior visita;

    @Column(nullable = false)
    private String descripcion;

    @Column(nullable = false)
    private BigDecimal cantidad;

    @Column(nullable = false)
    private BigDecimal precio;

    @Column(nullable = false)
    private BigDecimal importe;

    protected ServicioVisitaAnterior() {
        // Requerido por JPA.
    }

    public Long getId() {
        return id;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public BigDecimal getImporte() {
        return importe;
    }
}
