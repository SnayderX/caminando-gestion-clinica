package com.caminando.recordatorio.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.paciente.domain.Paciente;
import com.caminando.usuario.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Nota de recordatorio con fecha sobre un paciente (reunion del 2026-10-08,
 * ADR-125). Se ve en su ficha y, desde su fecha, en los Avisos de la Agenda
 * de sus sedes hasta que alguien la marca hecha. El texto no se edita.
 */
@Entity
@Table(name = "recordatorio_paciente")
public class RecordatorioPaciente extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false, updatable = false)
    private Paciente paciente;

    @Column(name = "fecha", nullable = false, updatable = false)
    private LocalDate fecha;

    @Column(name = "texto", nullable = false, updatable = false)
    private String texto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "creado_por_id", nullable = false, updatable = false)
    private Usuario creadoPor;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hecho_por_id")
    private Usuario hechoPor;

    @Column(name = "hecho_en")
    private Instant hechoEn;

    protected RecordatorioPaciente() {
        // Requerido por JPA.
    }

    public RecordatorioPaciente(Paciente paciente, LocalDate fecha, String texto, Usuario creadoPor, Instant creadoEn) {
        this.paciente = paciente;
        this.fecha = fecha;
        this.texto = texto;
        this.creadoPor = creadoPor;
        this.creadoEn = creadoEn;
    }

    public void marcarHecho(Usuario quien, Instant cuando) {
        this.hechoPor = quien;
        this.hechoEn = cuando;
    }

    public boolean estaHecho() {
        return hechoEn != null;
    }

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public String getTexto() {
        return texto;
    }

    public Usuario getCreadoPor() {
        return creadoPor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public Usuario getHechoPor() {
        return hechoPor;
    }

    public Instant getHechoEn() {
        return hechoEn;
    }
}
