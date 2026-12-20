package com.caminando.historialanterior.domain;

import com.caminando.paciente.domain.Paciente;
import com.caminando.sede.domain.Sede;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.Immutable;

/**
 * Una visita del paciente en el sistema anterior (ADR-129): la atencion con lo
 * cobrado, unida a su cita del mismo dia cuando la habia, o la cita sola.
 *
 * <p>Es de solo lectura: la carga la migracion y la aplicacion no la crea ni
 * la cambia. Por eso no tiene constructor publico ni setters. El especialista
 * es el nombre tal como estaba, porque no es un especialista de Caminando; la
 * hora falta cuando la atencion no tenia cita.
 */
@Entity
@Immutable
@Table(name = "historial_anterior")
public class VisitaAnterior {

    @Id
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false)
    private Sede sede;

    @Column(nullable = false)
    private LocalDate fecha;

    private LocalTime hora;

    private String especialista;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVisitaAnterior estado;

    @Column(name = "estado_original")
    private String estadoOriginal;

    private String procedimiento;

    private String observaciones;

    private BigDecimal total;

    @OneToMany(mappedBy = "visita", fetch = FetchType.LAZY)
    @OrderBy("id")
    private List<ServicioVisitaAnterior> servicios = new ArrayList<>();

    protected VisitaAnterior() {
        // Requerido por JPA. Las filas las crea la migracion, nunca la aplicacion.
    }

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public Sede getSede() {
        return sede;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalTime getHora() {
        return hora;
    }

    public String getEspecialista() {
        return especialista;
    }

    public EstadoVisitaAnterior getEstado() {
        return estado;
    }

    public String getEstadoOriginal() {
        return estadoOriginal;
    }

    public String getProcedimiento() {
        return procedimiento;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public List<ServicioVisitaAnterior> getServicios() {
        return servicios;
    }
}
