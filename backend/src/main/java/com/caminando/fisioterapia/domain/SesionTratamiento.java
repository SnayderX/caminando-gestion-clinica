package com.caminando.fisioterapia.domain;

import com.caminando.atencion.domain.Atencion;
import com.caminando.common.domain.EntidadAuditable;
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

/**
 * Sesion N de un plan de tratamiento (Fase 2, ADR-097; RF-25).
 *
 * <p>Es 1:1 con la {@link Atencion} de una cita de Fisioterapia: lo comun a
 * toda atencion (procedimientos, dolor, observacion) vive alli; aqui solo el
 * numero dentro del plan y la evolucion. El dolor de la curva es el {@code
 * dolorInicio} de la atencion. Una sesion no se borra ni cambia de plan.
 */
@Entity
@Table(name = "sesion_tratamiento")
public class SesionTratamiento extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_tratamiento_id", nullable = false, updatable = false)
    private PlanTratamiento plan;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atencion_id", nullable = false, unique = true, updatable = false)
    private Atencion atencion;

    @Column(name = "numero", nullable = false, updatable = false)
    private int numero;

    @Column(name = "evolucion")
    private String evolucion;

    protected SesionTratamiento() {
        // Requerido por JPA.
    }

    public SesionTratamiento(PlanTratamiento plan, Atencion atencion, int numero, String evolucion) {
        this.plan = plan;
        this.atencion = atencion;
        this.numero = numero;
        this.evolucion = evolucion;
    }

    public Long getId() {
        return id;
    }

    public PlanTratamiento getPlan() {
        return plan;
    }

    public Atencion getAtencion() {
        return atencion;
    }

    public int getNumero() {
        return numero;
    }

    public String getEvolucion() {
        return evolucion;
    }

    public void setEvolucion(String evolucion) {
        this.evolucion = evolucion;
    }
}
