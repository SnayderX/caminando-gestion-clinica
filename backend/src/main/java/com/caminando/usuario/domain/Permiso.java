package com.caminando.usuario.domain;

import com.caminando.common.domain.EntidadAuditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Permiso granular identificado por codigo. Vestigio de un esquema de
 * permisos configurables por cuenta que no se construyo: la matriz de
 * permisos por rol quedo fija en codigo (RF-21, ADR-117), sin pantalla de
 * edicion.
 */
@Entity
@Table(name = "permiso")
public class Permiso extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true)
    private String codigo;

    protected Permiso() {
        // Requerido por JPA.
    }

    public Permiso(String codigo) {
        this.codigo = codigo;
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }
}
