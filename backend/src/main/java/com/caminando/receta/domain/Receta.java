package com.caminando.receta.domain;

import com.caminando.atencion.domain.Atencion;
import com.caminando.common.domain.EntidadAuditable;
import com.caminando.documento.domain.DocumentoClinico;
import com.caminando.especialista.domain.Especialista;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Receta emitida desde una atencion (Fase 2, ADR-097, ADR-101; RF-16, CU-14).
 *
 * <p>Es inmutable (RB-33): no tiene setters, ni se elimina; para corregirla se
 * emite otra, por eso una atencion puede tener varias. El PDF con membrete es
 * un {@link DocumentoClinico} de categoria {@code RECETA} en la historia del
 * paciente; aqui quedan los datos estructurados para mostrarlos y reemitir.
 * La firma el especialista de la cita; {@code emitidaPor} es quien la cargo
 * (Recepcion o Administracion pueden hacerlo en su nombre, ADR-094).
 */
@Entity
@Table(name = "receta")
public class Receta extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atencion_id", nullable = false, updatable = false)
    private Atencion atencion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "especialista_id", nullable = false, updatable = false)
    private Especialista especialista;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "emitida_por_id", nullable = false, updatable = false)
    private Usuario emitidaPor;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "documento_clinico_id", nullable = false, unique = true, updatable = false)
    private DocumentoClinico documento;

    @Column(name = "indicaciones", updatable = false)
    private String indicaciones;

    /** Cuidados generales, distintos de las indicaciones de los medicamentos (pedido del cliente, 2026-09-04). */
    @Column(name = "recomendaciones", updatable = false)
    private String recomendaciones;

    @Column(name = "emitida_en", nullable = false, updatable = false)
    private Instant emitidaEn;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "receta_linea", joinColumns = @JoinColumn(name = "receta_id"))
    @OrderColumn(name = "orden")
    private List<LineaReceta> lineas = new ArrayList<>();

    protected Receta() {
        // Requerido por JPA.
    }

    public Receta(
            Atencion atencion,
            Especialista especialista,
            Usuario emitidaPor,
            DocumentoClinico documento,
            String indicaciones,
            String recomendaciones,
            Instant emitidaEn,
            List<LineaReceta> lineas) {
        this.atencion = atencion;
        this.especialista = especialista;
        this.emitidaPor = emitidaPor;
        this.documento = documento;
        this.indicaciones = indicaciones;
        this.recomendaciones = recomendaciones;
        this.emitidaEn = emitidaEn;
        this.lineas = new ArrayList<>(lineas);
    }

    public Long getId() {
        return id;
    }

    public Atencion getAtencion() {
        return atencion;
    }

    public Especialista getEspecialista() {
        return especialista;
    }

    public Usuario getEmitidaPor() {
        return emitidaPor;
    }

    public DocumentoClinico getDocumento() {
        return documento;
    }

    public String getIndicaciones() {
        return indicaciones;
    }

    public String getRecomendaciones() {
        return recomendaciones;
    }

    public Instant getEmitidaEn() {
        return emitidaEn;
    }

    public List<LineaReceta> getLineas() {
        return List.copyOf(lineas);
    }
}
