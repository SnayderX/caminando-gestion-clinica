package com.caminando.pago.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.sede.domain.Sede;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hibernate.annotations.BatchSize;

/**
 * Un pago ya cobrado fuera del sistema (RF-17, RB-26): que cobra ({@link
 * TipoPago}), importe original, descuento con motivo (opcional, sin limite;
 * decisiones del equipo del 2026-09-13, ADR-114), monto cobrado en soles,
 * metodo, quien y cuando lo registro y un concepto legible. Lo unico que
 * cambia despues es su anulacion, que exige motivo y guarda quien y cuando;
 * no se elimina. El concepto (una venta, una cita) apunta al pago, no al
 * reves, para que este modulo no dependa de los que cobran.
 */
@Entity
@Table(name = "pago")
public class Pago extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, updatable = false)
    private TipoPago tipo;

    /** Lo que costaba antes del descuento. */
    @Column(name = "importe_original", nullable = false, updatable = false)
    private BigDecimal importeOriginal;

    /** Cero si no hubo; si lo hay, {@code motivoDescuento} es obligatorio. */
    @Column(name = "descuento", nullable = false, updatable = false)
    private BigDecimal descuento;

    @Column(name = "motivo_descuento", updatable = false)
    private String motivoDescuento;

    /** Lo cobrado de verdad: importe original menos descuento. */
    @Column(name = "monto", nullable = false, updatable = false)
    private BigDecimal monto;

    /** El metodo cuando hay uno solo; nulo si el pago se dividio (decision del 2026-12-10). */
    @Enumerated(EnumType.STRING)
    @Column(name = "metodo", updatable = false)
    private MetodoPago metodo;

    /** Lo cobrado con cada metodo; suman {@code monto}. Siempre hay al menos una. */
    @OneToMany(mappedBy = "pago", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 100)
    private List<ParteDePago> partes = new ArrayList<>();

    @Column(name = "concepto", nullable = false)
    private String concepto;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    private EstadoPago estado = EstadoPago.REGISTRADO;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_id", nullable = false, updatable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_en", nullable = false, updatable = false)
    private Instant registradoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "anulado_por_id")
    private Usuario anuladoPor;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "motivo_anulacion")
    private String motivoAnulacion;

    protected Pago() {
        // Requerido por JPA.
    }

    /** Sin descuento: lo que cobra la venta (ADR-105). */
    public Pago(
            Sede sede,
            TipoPago tipo,
            BigDecimal importe,
            MetodoPago metodo,
            String concepto,
            Usuario registradoPor,
            Instant registradoEn) {
        this(sede, tipo, importe, BigDecimal.ZERO, null, metodo, concepto, registradoPor, registradoEn);
    }

    /**
     * Con descuento opcional (ADR-114). Quien lo construye ya valido que el
     * descuento no supera el importe y que lleva motivo si es mayor que cero.
     */
    public Pago(
            Sede sede,
            TipoPago tipo,
            BigDecimal importeOriginal,
            BigDecimal descuento,
            String motivoDescuento,
            MetodoPago metodo,
            String concepto,
            Usuario registradoPor,
            Instant registradoEn) {
        this.sede = sede;
        this.tipo = tipo;
        this.importeOriginal = importeOriginal;
        this.descuento = descuento;
        this.motivoDescuento = motivoDescuento;
        this.monto = importeOriginal.subtract(descuento);
        this.metodo = metodo;
        this.partes.add(new ParteDePago(this, metodo, this.monto));
        this.concepto = concepto;
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
    }

    /**
     * Dividido entre metodos (decision del 2026-12-10). Quien lo construye ya
     * valido que las partes suman el importe menos el descuento y que no
     * repiten metodo; con una sola parte es un pago corriente.
     */
    public Pago(
            Sede sede,
            TipoPago tipo,
            BigDecimal importeOriginal,
            BigDecimal descuento,
            String motivoDescuento,
            List<ParteDePago.Datos> partes,
            String concepto,
            Usuario registradoPor,
            Instant registradoEn) {
        this.sede = sede;
        this.tipo = tipo;
        this.importeOriginal = importeOriginal;
        this.descuento = descuento;
        this.motivoDescuento = motivoDescuento;
        this.monto = importeOriginal.subtract(descuento);
        this.metodo = partes.size() == 1 ? partes.get(0).metodo() : null;
        this.concepto = concepto;
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
        for (ParteDePago.Datos parte : partes) {
            this.partes.add(new ParteDePago(this, parte.metodo(), parte.monto()));
        }
    }

    /** «Efectivo» o, si se dividio, «Efectivo S/ 50.00 + Yape S/ 30.00». */
    public String descripcionMetodo() {
        if (partes.size() <= 1) {
            return (metodo != null ? metodo : partes.get(0).getMetodo()).etiqueta();
        }
        StringBuilder texto = new StringBuilder();
        for (ParteDePago parte : partes) {
            if (!texto.isEmpty()) {
                texto.append(" + ");
            }
            texto.append(parte.getMetodo().etiqueta()).append(" S/ ").append(parte.getMonto());
        }
        return texto.toString();
    }

    public boolean estaAnulado() {
        return estado == EstadoPago.ANULADO;
    }

    /** Deja el pago anulado con motivo, quien y cuando. El servicio comprueba antes que no lo estuviera. */
    public void anular(String motivo, Usuario quien, Instant cuando) {
        this.estado = EstadoPago.ANULADO;
        this.motivoAnulacion = motivo;
        this.anuladoPor = quien;
        this.anuladoEn = cuando;
    }

    /** El concepto se completa cuando el que cobra ya tiene identificador (la venta nace despues del pago). */
    public void describir(String concepto) {
        this.concepto = concepto;
    }

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public TipoPago getTipo() {
        return tipo;
    }

    public BigDecimal getImporteOriginal() {
        return importeOriginal;
    }

    public BigDecimal getDescuento() {
        return descuento;
    }

    public String getMotivoDescuento() {
        return motivoDescuento;
    }

    public boolean tieneDescuento() {
        return descuento != null && descuento.signum() > 0 && motivoDescuento != null;
    }

    /**
     * Si Recepcion cambio el precio al cobrar, sin motivo (pedido de la
     * clinica del 2026-12-15): el descuento guarda la diferencia, negativa si
     * se cobro de mas.
     */
    public boolean tienePrecioCambiado() {
        return descuento != null && descuento.signum() != 0 && motivoDescuento == null;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public MetodoPago getMetodo() {
        return metodo;
    }

    public List<ParteDePago> getPartes() {
        return Collections.unmodifiableList(partes);
    }

    public String getConcepto() {
        return concepto;
    }

    public EstadoPago getEstado() {
        return estado;
    }

    public Usuario getRegistradoPor() {
        return registradoPor;
    }

    public Instant getRegistradoEn() {
        return registradoEn;
    }

    public Usuario getAnuladoPor() {
        return anuladoPor;
    }

    public Instant getAnuladoEn() {
        return anuladoEn;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }
}
