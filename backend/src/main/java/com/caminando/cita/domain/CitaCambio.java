package com.caminando.cita.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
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

/**
 * Un movimiento de una cita (reunion con el cliente del 2026-10-08, ADR-124):
 * especialista, inicio y duracion de antes y de despues, quien, cuando y por
 * que. Lo deja reprogramar, arrastrar en la rejilla o correr un bloque. Es
 * inmutable.
 */
@Entity
@Table(name = "cita_cambio")
public class CitaCambio extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cita_id", nullable = false, updatable = false)
    private Cita cita;

    /** Nulo si la cita estaba sin asignar (decision del 2026-12-10). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "especialista_anterior_id", updatable = false)
    private Especialista especialistaAnterior;

    /** Nulo si la cita volvio a sin asignar (pedido de la clinica del 2026-12-15). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "especialista_nuevo_id", updatable = false)
    private Especialista especialistaNuevo;

    @Column(name = "inicio_anterior", nullable = false, updatable = false)
    private Instant inicioAnterior;

    @Column(name = "inicio_nuevo", nullable = false, updatable = false)
    private Instant inicioNuevo;

    @Column(name = "duracion_anterior", nullable = false, updatable = false)
    private int duracionAnterior;

    @Column(name = "duracion_nueva", nullable = false, updatable = false)
    private int duracionNueva;

    @Column(name = "motivo", updatable = false)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "realizado_por_id", nullable = false, updatable = false)
    private Usuario realizadoPor;

    @Column(name = "realizado_en", nullable = false, updatable = false)
    private Instant realizadoEn;

    protected CitaCambio() {
        // Requerido por JPA.
    }

    /**
     * Toma el antes de la cita tal como esta; el despues se fija con {@link
     * #registrarDespues} una vez movida.
     */
    public CitaCambio(Cita cita, String motivo, Usuario realizadoPor, Instant realizadoEn) {
        this.cita = cita;
        this.especialistaAnterior = cita.getEspecialista();
        this.inicioAnterior = cita.getFechaHoraInicio();
        this.duracionAnterior = cita.getDuracionMinutos();
        this.motivo = motivo;
        this.realizadoPor = realizadoPor;
        this.realizadoEn = realizadoEn;
    }

    public void registrarDespues() {
        this.especialistaNuevo = cita.getEspecialista();
        this.inicioNuevo = cita.getFechaHoraInicio();
        this.duracionNueva = cita.getDuracionMinutos();
    }

    public Long getId() {
        return id;
    }

    public Cita getCita() {
        return cita;
    }

    public Especialista getEspecialistaAnterior() {
        return especialistaAnterior;
    }

    public Especialista getEspecialistaNuevo() {
        return especialistaNuevo;
    }

    public Instant getInicioAnterior() {
        return inicioAnterior;
    }

    public Instant getInicioNuevo() {
        return inicioNuevo;
    }

    public int getDuracionAnterior() {
        return duracionAnterior;
    }

    public int getDuracionNueva() {
        return duracionNueva;
    }

    public String getMotivo() {
        return motivo;
    }

    public Usuario getRealizadoPor() {
        return realizadoPor;
    }

    public Instant getRealizadoEn() {
        return realizadoEn;
    }
}
