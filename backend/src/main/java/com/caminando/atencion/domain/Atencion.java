package com.caminando.atencion.domain;

import com.caminando.cita.domain.Cita;
import com.caminando.common.domain.EntidadAuditable;
import com.caminando.fisioterapia.domain.SesionTratamiento;
import com.caminando.inventario.domain.InsumoConsumido;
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
 * Atencion de una cita (RF-10; CU-10). Es 1:1 con {@link Cita} (ADR-037): se
 * registra cuando la cita pasa a {@code ATENDIDO}.
 *
 * <p>Desde Fase 2 (ADR-097) registra los procedimientos realizados (del
 * catalogo de la especialidad del especialista, RB-27), diagnostico,
 * indicaciones, dolor al inicio (0-10) y la proxima cita sugerida en dias,
 * ademas de la observacion libre. Guarda quien la registro (no siempre es el
 * especialista: Recepcion y Administracion pueden hacerlo, ADR-094) y quien la
 * modifico por ultima vez (RB-32). El especialista y el paciente no se
 * repiten aqui: se derivan de la cita (ADR-033). Las fotos son documentos
 * clinicos que apuntan a esta atencion.
 *
 * <p>Los procedimientos llevan su precio congelado al registrarla (ADR-103):
 * el importe de la cita sale de aqui y no cambia cuando cambia el catalogo.
 * Los insumos consumidos son costo y no se cobran (ADR-104).
 */
@Entity
@Table(name = "atencion")
public class Atencion extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cita_id", nullable = false, unique = true, updatable = false)
    private Cita cita;

    @Column(name = "observacion")
    private String observacion;

    @Column(name = "diagnostico")
    private String diagnostico;

    @Column(name = "indicaciones")
    private String indicaciones;

    @Column(name = "dolor_inicio")
    private Integer dolorInicio;

    @Column(name = "proxima_cita_dias")
    private Integer proximaCitaDias;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "atencion_procedimiento", joinColumns = @JoinColumn(name = "atencion_id"))
    private List<ProcedimientoRealizado> procedimientos = new ArrayList<>();

    /** Insumos que consumio de verdad (RB-28), ya ajustados por el especialista; los mueve el inventario. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "atencion_insumo", joinColumns = @JoinColumn(name = "atencion_id"))
    private List<InsumoConsumido> insumos = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registrada_por_id", updatable = false)
    private Usuario registradaPor;

    @Column(name = "modificada_en")
    private Instant modificadaEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "modificada_por_id")
    private Usuario modificadaPor;

    /**
     * Sesion del plan de tratamiento de Fisioterapia a la que pertenece esta
     * atencion (Fase 2, RF-25); nula en el resto de atenciones. La posee la
     * sesion; aqui solo se navega.
     */
    @OneToOne(mappedBy = "atencion", fetch = FetchType.LAZY)
    private SesionTratamiento sesion;

    protected Atencion() {
        // Requerido por JPA.
    }

    /** Sin quien la registro: solo para pruebas del modelo y datos anteriores a Fase 2. */
    public Atencion(Cita cita, String observacion) {
        this(cita, observacion, null);
    }

    public Atencion(Cita cita, String observacion, Usuario registradaPor) {
        this.cita = cita;
        this.observacion = observacion;
        this.registradaPor = registradaPor;
    }

    /** Deja constancia de quien la corrigio y cuando (RB-32); el texto anterior no se conserva. */
    public void marcarModificada(Usuario por, Instant en) {
        this.modificadaPor = por;
        this.modificadaEn = en;
    }

    /**
     * Importe de la cita: la suma de los precios congelados de los
     * procedimientos (ADR-103), salvo los que cubre un paquete (ADR-125). Los
     * insumos no entran: no se cobran (ADR-104). Es lo que leera el reporte.
     */
    public BigDecimal importeTotal() {
        return procedimientos.stream().map(ProcedimientoRealizado::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Si algun procedimiento consumio una sesion de paquete (ADR-125). */
    public boolean usaPaquete() {
        return procedimientos.stream().anyMatch(realizado -> realizado.getPaquete() != null);
    }

    public Long getId() {
        return id;
    }

    public Cita getCita() {
        return cita;
    }

    public String getObservacion() {
        return observacion;
    }

    public void setObservacion(String observacion) {
        this.observacion = observacion;
    }

    public String getDiagnostico() {
        return diagnostico;
    }

    public void setDiagnostico(String diagnostico) {
        this.diagnostico = diagnostico;
    }

    public String getIndicaciones() {
        return indicaciones;
    }

    public void setIndicaciones(String indicaciones) {
        this.indicaciones = indicaciones;
    }

    public Integer getDolorInicio() {
        return dolorInicio;
    }

    public void setDolorInicio(Integer dolorInicio) {
        this.dolorInicio = dolorInicio;
    }

    public Integer getProximaCitaDias() {
        return proximaCitaDias;
    }

    public void setProximaCitaDias(Integer proximaCitaDias) {
        this.proximaCitaDias = proximaCitaDias;
    }

    public List<ProcedimientoRealizado> getProcedimientos() {
        return procedimientos;
    }

    public List<InsumoConsumido> getInsumos() {
        return insumos;
    }

    public Usuario getRegistradaPor() {
        return registradaPor;
    }

    public Instant getModificadaEn() {
        return modificadaEn;
    }

    public Usuario getModificadaPor() {
        return modificadaPor;
    }

    public SesionTratamiento getSesion() {
        return sesion;
    }

    /** Mantiene el lado inverso al dia cuando la sesion se crea en la misma transaccion. */
    public void vincularSesion(SesionTratamiento sesion) {
        this.sesion = sesion;
    }
}
