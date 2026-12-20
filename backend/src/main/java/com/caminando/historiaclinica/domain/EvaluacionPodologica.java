package com.caminando.historiaclinica.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Ficha de evaluacion inicial podologica (Fase 2, ADR-097; RF-24, CU-18).
 *
 * <p>Una por historia clinica: la abre el Especialista en la primera consulta
 * y se edita despues sobre la misma ficha (no hay versiones). Guarda quien la
 * hizo y la fecha de la evaluacion, que no es la de creacion del registro.
 *
 * <p>Lo que se explora por pie (tipo, alteraciones, pulsos, sensibilidad) va
 * en columnas separadas para derecho e izquierdo; las alteraciones, que son
 * varias, en una coleccion de pares (pie, alteracion). Los valores cerrados
 * son enumeraciones del codigo, no catalogo de base de datos, porque la
 * ficha esta aprobada tal cual y cambiarla es un ADR.
 */
@Entity
@Table(name = "evaluacion_podologica")
public class EvaluacionPodologica extends EntidadAuditable {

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

    @Column(name = "motivo_consulta")
    private String motivoConsulta;

    @Column(name = "calzado_habitual")
    private String calzadoHabitual;

    @Column(name = "actividad")
    private String actividad;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_pie_derecho")
    private TipoPie tipoPieDerecho;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_pie_izquierdo")
    private TipoPie tipoPieIzquierdo;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "evaluacion_podologica_alteracion",
            joinColumns = @JoinColumn(name = "evaluacion_podologica_id"))
    private Set<AlteracionEnPie> alteraciones = new LinkedHashSet<>();

    @Column(name = "alteracion_otra_derecho")
    private String alteracionOtraDerecho;

    @Column(name = "alteracion_otra_izquierdo")
    private String alteracionOtraIzquierdo;

    @Enumerated(EnumType.STRING)
    @Column(name = "riesgo_pie_diabetico", nullable = false)
    private RiesgoPieDiabetico riesgoPieDiabetico = RiesgoPieDiabetico.NO_APLICA;

    @Enumerated(EnumType.STRING)
    @Column(name = "pulsos_derecho")
    private EstadoPulsos pulsosDerecho;

    @Enumerated(EnumType.STRING)
    @Column(name = "pulsos_izquierdo")
    private EstadoPulsos pulsosIzquierdo;

    @Enumerated(EnumType.STRING)
    @Column(name = "sensibilidad_derecho")
    private Sensibilidad sensibilidadDerecho;

    @Enumerated(EnumType.STRING)
    @Column(name = "sensibilidad_izquierdo")
    private Sensibilidad sensibilidadIzquierdo;

    @Column(name = "piel_unas")
    private String pielUnas;

    @Column(name = "marcha")
    private String marcha;

    @Column(name = "diagnostico_inicial")
    private String diagnosticoInicial;

    @Column(name = "plan_inicial")
    private String planInicial;

    protected EvaluacionPodologica() {
        // Requerido por JPA.
    }

    public EvaluacionPodologica(HistoriaClinica historia, Especialista especialista, LocalDate fecha) {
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

    public String getMotivoConsulta() {
        return motivoConsulta;
    }

    public void setMotivoConsulta(String motivoConsulta) {
        this.motivoConsulta = motivoConsulta;
    }

    public String getCalzadoHabitual() {
        return calzadoHabitual;
    }

    public void setCalzadoHabitual(String calzadoHabitual) {
        this.calzadoHabitual = calzadoHabitual;
    }

    public String getActividad() {
        return actividad;
    }

    public void setActividad(String actividad) {
        this.actividad = actividad;
    }

    public TipoPie getTipoPieDerecho() {
        return tipoPieDerecho;
    }

    public void setTipoPieDerecho(TipoPie tipoPieDerecho) {
        this.tipoPieDerecho = tipoPieDerecho;
    }

    public TipoPie getTipoPieIzquierdo() {
        return tipoPieIzquierdo;
    }

    public void setTipoPieIzquierdo(TipoPie tipoPieIzquierdo) {
        this.tipoPieIzquierdo = tipoPieIzquierdo;
    }

    public Set<AlteracionEnPie> getAlteraciones() {
        return alteraciones;
    }

    public String getAlteracionOtraDerecho() {
        return alteracionOtraDerecho;
    }

    public void setAlteracionOtraDerecho(String alteracionOtraDerecho) {
        this.alteracionOtraDerecho = alteracionOtraDerecho;
    }

    public String getAlteracionOtraIzquierdo() {
        return alteracionOtraIzquierdo;
    }

    public void setAlteracionOtraIzquierdo(String alteracionOtraIzquierdo) {
        this.alteracionOtraIzquierdo = alteracionOtraIzquierdo;
    }

    public RiesgoPieDiabetico getRiesgoPieDiabetico() {
        return riesgoPieDiabetico;
    }

    public void setRiesgoPieDiabetico(RiesgoPieDiabetico riesgoPieDiabetico) {
        this.riesgoPieDiabetico = riesgoPieDiabetico;
    }

    public EstadoPulsos getPulsosDerecho() {
        return pulsosDerecho;
    }

    public void setPulsosDerecho(EstadoPulsos pulsosDerecho) {
        this.pulsosDerecho = pulsosDerecho;
    }

    public EstadoPulsos getPulsosIzquierdo() {
        return pulsosIzquierdo;
    }

    public void setPulsosIzquierdo(EstadoPulsos pulsosIzquierdo) {
        this.pulsosIzquierdo = pulsosIzquierdo;
    }

    public Sensibilidad getSensibilidadDerecho() {
        return sensibilidadDerecho;
    }

    public void setSensibilidadDerecho(Sensibilidad sensibilidadDerecho) {
        this.sensibilidadDerecho = sensibilidadDerecho;
    }

    public Sensibilidad getSensibilidadIzquierdo() {
        return sensibilidadIzquierdo;
    }

    public void setSensibilidadIzquierdo(Sensibilidad sensibilidadIzquierdo) {
        this.sensibilidadIzquierdo = sensibilidadIzquierdo;
    }

    public String getPielUnas() {
        return pielUnas;
    }

    public void setPielUnas(String pielUnas) {
        this.pielUnas = pielUnas;
    }

    public String getMarcha() {
        return marcha;
    }

    public void setMarcha(String marcha) {
        this.marcha = marcha;
    }

    public String getDiagnosticoInicial() {
        return diagnosticoInicial;
    }

    public void setDiagnosticoInicial(String diagnosticoInicial) {
        this.diagnosticoInicial = diagnosticoInicial;
    }

    public String getPlanInicial() {
        return planInicial;
    }

    public void setPlanInicial(String planInicial) {
        this.planInicial = planInicial;
    }
}
