package com.caminando.historiaclinica.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Condicion que condiciona el tratamiento (diabetes, anticoagulantes...),
 * catalogo fijo sembrado por migracion (Fase 2, ADR-097). No se gestiona en
 * pantalla: cambiarlo es una decision clinica.
 */
@Entity
@Table(name = "condicion_clinica")
public class CondicionClinica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true)
    private String codigo;

    @Column(name = "nombre", nullable = false)
    private String nombre;

    @Column(name = "orden", nullable = false)
    private int orden;

    protected CondicionClinica() {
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
