package com.caminando.caja.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * El arqueo de un dia en una sede tal como se firmo (RF-18; decisiones del
 * equipo del 2026-09-13, puntos 7 a 10; ADR-115). Congela el efectivo
 * esperado, el contado, la diferencia y el total cobrado; los totales por
 * metodo y por tipo se recalculan de los pagos al consultarlo. Uno por sede
 * y dia, no se reabre ni se edita: todas las columnas son {@code updatable =
 * false}.
 */
@Entity
@Table(name = "cierre_caja")
public class CierreCaja extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @Column(name = "fecha", nullable = false, updatable = false)
    private LocalDate fecha;

    /** Suma de lo cobrado en efectivo ese dia, segun los pagos vigentes al cerrar. */
    @Column(name = "efectivo_esperado", nullable = false, updatable = false)
    private BigDecimal efectivoEsperado;

    /** Lo que quien cierra conto en la caja fisica. */
    @Column(name = "efectivo_contado", nullable = false, updatable = false)
    private BigDecimal efectivoContado;

    /** Contado menos esperado: negativo si falta, positivo si sobra. */
    @Column(name = "diferencia", nullable = false, updatable = false)
    private BigDecimal diferencia;

    /** Suma de lo cobrado por todos los metodos ese dia, segun los pagos vigentes al cerrar. */
    @Column(name = "total_cobrado", nullable = false, updatable = false)
    private BigDecimal totalCobrado;

    @Column(name = "observaciones", updatable = false)
    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cerrado_por_id", nullable = false, updatable = false)
    private Usuario cerradoPor;

    @Column(name = "cerrado_en", nullable = false, updatable = false)
    private Instant cerradoEn;

    protected CierreCaja() {
        // Requerido por JPA.
    }

    public CierreCaja(
            Sede sede,
            LocalDate fecha,
            BigDecimal efectivoEsperado,
            BigDecimal efectivoContado,
            BigDecimal totalCobrado,
            String observaciones,
            Usuario cerradoPor,
            Instant cerradoEn) {
        this.sede = sede;
        this.fecha = fecha;
        this.efectivoEsperado = efectivoEsperado;
        this.efectivoContado = efectivoContado;
        this.diferencia = efectivoContado.subtract(efectivoEsperado);
        this.totalCobrado = totalCobrado;
        this.observaciones = observaciones;
        this.cerradoPor = cerradoPor;
        this.cerradoEn = cerradoEn;
    }

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public BigDecimal getEfectivoEsperado() {
        return efectivoEsperado;
    }

    public BigDecimal getEfectivoContado() {
        return efectivoContado;
    }

    public BigDecimal getDiferencia() {
        return diferencia;
    }

    public BigDecimal getTotalCobrado() {
        return totalCobrado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public Usuario getCerradoPor() {
        return cerradoPor;
    }

    public Instant getCerradoEn() {
        return cerradoEn;
    }
}
