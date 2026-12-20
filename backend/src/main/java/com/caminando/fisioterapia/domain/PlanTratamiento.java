package com.caminando.fisioterapia.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
import com.caminando.historiaclinica.domain.HistoriaClinica;
import com.caminando.usuario.domain.Usuario;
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
import java.time.LocalDate;

/**
 * Plan de tratamiento de Fisioterapia (Fase 2, ADR-097; RF-25, CU-19).
 *
 * <p>Lo abre el especialista de Fisioterapia sobre la historia del paciente:
 * objetivo, sesiones previstas y fecha de inicio. Un paciente puede tener
 * varios a lo largo del tiempo, pero solo uno {@code ACTIVO} a la vez (indice
 * unico parcial en la migracion V14). Se completa al alcanzar las sesiones
 * previstas o cuando el especialista lo cierra; se abandona con motivo. Un
 * plan cerrado no se reabre: se abre otro.
 */
@Entity
@Table(name = "plan_tratamiento")
public class PlanTratamiento extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "historia_clinica_id", nullable = false, updatable = false)
    private HistoriaClinica historia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "especialista_id", nullable = false)
    private Especialista especialista;

    @Column(name = "objetivo")
    private String objetivo;

    @Column(name = "sesiones_previstas", nullable = false)
    private int sesionesPrevistas;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    private EstadoPlanTratamiento estado = EstadoPlanTratamiento.ACTIVO;

    @Column(name = "motivo_cierre")
    private String motivoCierre;

    @Column(name = "cerrado_en")
    private Instant cerradoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cerrado_por_id")
    private Usuario cerradoPor;

    protected PlanTratamiento() {
        // Requerido por JPA.
    }

    public PlanTratamiento(
            HistoriaClinica historia,
            Especialista especialista,
            String objetivo,
            int sesionesPrevistas,
            LocalDate fechaInicio) {
        this.historia = historia;
        this.especialista = especialista;
        this.objetivo = objetivo;
        this.sesionesPrevistas = sesionesPrevistas;
        this.fechaInicio = fechaInicio;
    }

    public boolean estaActivo() {
        return estado == EstadoPlanTratamiento.ACTIVO;
    }

    /** Cierra el plan como completado o abandonado, dejando quien y cuando. */
    public void cerrar(EstadoPlanTratamiento estadoFinal, String motivo, Usuario por, Instant en) {
        this.estado = estadoFinal;
        this.motivoCierre = motivo;
        this.cerradoPor = por;
        this.cerradoEn = en;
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

    public String getObjetivo() {
        return objetivo;
    }

    public void setObjetivo(String objetivo) {
        this.objetivo = objetivo;
    }

    public int getSesionesPrevistas() {
        return sesionesPrevistas;
    }

    public void setSesionesPrevistas(int sesionesPrevistas) {
        this.sesionesPrevistas = sesionesPrevistas;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(LocalDate fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public EstadoPlanTratamiento getEstado() {
        return estado;
    }

    public String getMotivoCierre() {
        return motivoCierre;
    }

    public Instant getCerradoEn() {
        return cerradoEn;
    }

    public Usuario getCerradoPor() {
        return cerradoPor;
    }
}
