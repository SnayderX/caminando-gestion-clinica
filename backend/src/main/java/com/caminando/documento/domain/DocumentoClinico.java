package com.caminando.documento.domain;

import com.caminando.atencion.domain.Atencion;
import com.caminando.common.domain.EntidadAuditable;
import com.caminando.historiaclinica.domain.HistoriaClinica;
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

/**
 * Documento clinico asociado a la historia clinica del paciente (RB-19,
 * ADR-044).
 *
 * <p>La entidad guarda solo los metadatos y la referencia que devuelve la
 * abstraccion de almacenamiento; el contenido vive fuera de la base, de modo
 * que el dominio no queda acoplado a una implementacion concreta (ADR-023).
 */
@Entity
@Table(name = "documento_clinico")
public class DocumentoClinico extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "historia_clinica_id", nullable = false, updatable = false)
    private HistoriaClinica historiaClinica;

    /** Categoria clinica, no formato del archivo (ADR-034). */
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, updatable = false)
    private TipoDocumentoClinico tipo;

    /** Nombre con el que el usuario subio el archivo; es lo que ve en pantalla. */
    @Column(name = "nombre_archivo", nullable = false, updatable = false)
    private String nombreArchivo;

    @Column(name = "tipo_contenido", nullable = false, updatable = false)
    private String tipoContenido;

    @Column(name = "tamano_bytes", nullable = false, updatable = false)
    private long tamanoBytes;

    /** Clave opaca devuelta por el almacenamiento; solo este la interpreta. */
    @Column(name = "referencia_almacenamiento", nullable = false, unique = true, updatable = false)
    private String referenciaAlmacenamiento;

    /** Atencion a la que pertenece (fotos de la atencion, ADR-097); nula para el resto de documentos. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "atencion_id", updatable = false)
    private Atencion atencion;

    protected DocumentoClinico() {
        // Requerido por JPA.
    }

    public DocumentoClinico(
            HistoriaClinica historiaClinica,
            TipoDocumentoClinico tipo,
            String nombreArchivo,
            String tipoContenido,
            long tamanoBytes,
            String referenciaAlmacenamiento) {
        this.historiaClinica = historiaClinica;
        this.tipo = tipo;
        this.nombreArchivo = nombreArchivo;
        this.tipoContenido = tipoContenido;
        this.tamanoBytes = tamanoBytes;
        this.referenciaAlmacenamiento = referenciaAlmacenamiento;
    }

    public Long getId() {
        return id;
    }

    public HistoriaClinica getHistoriaClinica() {
        return historiaClinica;
    }

    public TipoDocumentoClinico getTipo() {
        return tipo;
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public String getTipoContenido() {
        return tipoContenido;
    }

    public long getTamanoBytes() {
        return tamanoBytes;
    }

    public String getReferenciaAlmacenamiento() {
        return referenciaAlmacenamiento;
    }

    public Atencion getAtencion() {
        return atencion;
    }

    public void setAtencion(Atencion atencion) {
        this.atencion = atencion;
    }
}
