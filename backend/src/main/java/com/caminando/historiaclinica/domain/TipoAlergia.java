package com.caminando.historiaclinica.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Alergia de la lista fija (latex, yodo...), sembrada por migracion (Fase 2,
 * ADR-097). Lo que no esta en la lista va en {@code HistoriaClinica.alergiaOtra}.
 */
@Entity
@Table(name = "tipo_alergia")
public class TipoAlergia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true)
    private String codigo;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "orden", nullable = false)
    private int orden;

    protected TipoAlergia() {
        // Requerido por JPA.
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public int getOrden() {
        return orden;
    }
}
