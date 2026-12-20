package com.caminando.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Accion relevante registrada para auditoria (RF-22, ADR-027).
 *
 * <p>Es una entidad autonoma: no tiene relaciones con los recursos auditados,
 * solo su tipo y su identificador, de modo que el registro sobreviva a la
 * eliminacion de estos (ADR-035). Por lo mismo el usuario se guarda por su
 * identificador de acceso y no por su id.
 *
 * <p>Solo se escribe: no se modifica ni se borra.
 */
@Entity
@Table(name = "registro_auditoria")
public class RegistroAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ocurrido_en", nullable = false, updatable = false)
    private Instant ocurridoEn;

    @Column(name = "identificador_acceso", nullable = false, updatable = false)
    private String identificadorAcceso;

    @Column(name = "accion", nullable = false, updatable = false)
    private String accion;

    @Column(name = "tipo_recurso", nullable = false, updatable = false)
    private String tipoRecurso;

    /** Identificador del recurso afectado; puede faltar si la accion no apunta a uno. */
    @Column(name = "id_recurso", updatable = false)
    private Long idRecurso;

    @Column(name = "detalle", updatable = false)
    private String detalle;

    protected RegistroAuditoria() {
        // Requerido por JPA.
    }

    public RegistroAuditoria(
            Instant ocurridoEn,
            String identificadorAcceso,
            String accion,
            String tipoRecurso,
            Long idRecurso,
            String detalle) {
        this.ocurridoEn = ocurridoEn;
        this.identificadorAcceso = identificadorAcceso;
        this.accion = accion;
        this.tipoRecurso = tipoRecurso;
        this.idRecurso = idRecurso;
        this.detalle = detalle;
    }

    public Long getId() {
        return id;
    }

    public Instant getOcurridoEn() {
        return ocurridoEn;
    }

    public String getIdentificadorAcceso() {
        return identificadorAcceso;
    }

    public String getAccion() {
        return accion;
    }

    public String getTipoRecurso() {
        return tipoRecurso;
    }

    public Long getIdRecurso() {
        return idRecurso;
    }

    public String getDetalle() {
        return detalle;
    }
}
