package com.caminando.parametro.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Un parametro del sistema (RF-13, ADR-112): clave estable, valor como texto
 * y quien y cuando lo cambio por ultima vez. El tipo del valor lo conoce el
 * servicio que lo lee; aqui solo se guarda.
 *
 * <p>Las filas las siembra la migracion; el servicio nunca crea claves
 * nuevas ni las borra, solo cambia valores.
 */
@Entity
@Table(name = "parametro")
public class Parametro extends EntidadAuditable {

    @Id
    @Column(name = "clave", nullable = false, updatable = false)
    private String clave;

    @Column(name = "valor", nullable = false)
    private String valor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizado_por_id")
    private Usuario actualizadoPor;

    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    protected Parametro() {
        // Requerido por JPA.
    }

    public Parametro(String clave, String valor) {
        this.clave = clave;
        this.valor = valor;
    }

    /** Cambia el valor dejando constancia de quien y cuando. */
    public void actualizar(String valorNuevo, Usuario quien, Instant cuando) {
        this.valor = valorNuevo;
        this.actualizadoPor = quien;
        this.actualizadoEn = cuando;
    }

    public String getClave() {
        return clave;
    }

    public String getValor() {
        return valor;
    }

    public Usuario getActualizadoPor() {
        return actualizadoPor;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }
}
