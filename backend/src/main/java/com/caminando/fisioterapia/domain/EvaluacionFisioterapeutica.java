package com.caminando.fisioterapia.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
import com.caminando.historiaclinica.domain.HistoriaClinica;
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
import java.time.LocalDate;

/**
 * Ficha de evaluacion fisioterapeutica inicial (Fase 2, ADR-097; RF-25).
 *
 * <p>Una por historia clinica, como la podologica (ADR-098): la abre el
 * especialista de Fisioterapia y se edita despues sobre la misma ficha, sin
 * versiones. Guarda quien la hizo y la fecha de la evaluacion. Todos los
 * campos clinicos son texto libre salvo el dolor (0-10) y las sesiones
 * previstas, que se proponen al abrir el plan de tratamiento.
 */
@Entity
@Table(name = "evaluacion_fisioterapeutica")
public class EvaluacionFisioterapeutica extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "historia_clinica_id", nullable = false, unique = true, updatable = false)
    private HistoriaClinica historia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "especialista_id", nullable = false)
    private Especialista especialista;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "motivo")
    private String motivo;

    @Column(name = "zona_afectada")
    private String zonaAfectada;

    @Column(name = "inicio_evolucion")
    private String inicioEvolucion;

    @Column(name = "dolor")
    private Integer dolor;

    @Column(name = "rango_movimiento")
    private String rangoMovimiento;

    @Column(name = "fuerza_muscular")
    private String fuerzaMuscular;

    @Column(name = "pruebas_funcionales")
    private String pruebasFuncionales;

    @Column(name = "objetivo")
    private String objetivo;

    @Column(name = "sesiones_previstas")
    private Integer sesionesPrevistas;

    protected EvaluacionFisioterapeutica() {
        // Requerido por JPA.
    }

    public EvaluacionFisioterapeutica(HistoriaClinica historia, Especialista especialista, LocalDate fecha) {
        this.historia = historia;
        this.especialista = especialista;
        this.fecha = fecha;
    }

    public Long getId() {
        return id;
    }

    public HistoriaClinica getHistoria() {
        return historia;
    }

    public Especialista getEspecialista() {
        return especialista;
    }

    public void setEspecialista(Especialista especialista) {
        this.especialista = especialista;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getZonaAfectada() {
        return zonaAfectada;
    }

    public void setZonaAfectada(String zonaAfectada) {
        this.zonaAfectada = zonaAfectada;
    }

    public String getInicioEvolucion() {
        return inicioEvolucion;
    }

    public void setInicioEvolucion(String inicioEvolucion) {
        this.inicioEvolucion = inicioEvolucion;
    }

    public Integer getDolor() {
        return dolor;
    }

    public void setDolor(Integer dolor) {
        this.dolor = dolor;
    }

    public String getRangoMovimiento() {
        return rangoMovimiento;
    }

    public void setRangoMovimiento(String rangoMovimiento) {
        this.rangoMovimiento = rangoMovimiento;
    }

    public String getFuerzaMuscular() {
        return fuerzaMuscular;
    }

    public void setFuerzaMuscular(String fuerzaMuscular) {
        this.fuerzaMuscular = fuerzaMuscular;
    }

    public String getPruebasFuncionales() {
        return pruebasFuncionales;
    }

    public void setPruebasFuncionales(String pruebasFuncionales) {
        this.pruebasFuncionales = pruebasFuncionales;
    }

    public String getObjetivo() {
        return objetivo;
    }

    public void setObjetivo(String objetivo) {
        this.objetivo = objetivo;
    }

    public Integer getSesionesPrevistas() {
        return sesionesPrevistas;
    }

    public void setSesionesPrevistas(Integer sesionesPrevistas) {
        this.sesionesPrevistas = sesionesPrevistas;
    }
}
