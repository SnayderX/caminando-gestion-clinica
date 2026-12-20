package com.caminando.cita.domain;

import com.caminando.common.domain.EntidadAuditable;
import com.caminando.especialista.domain.Especialista;
import com.caminando.paciente.domain.Paciente;
import com.caminando.pago.domain.Pago;
import com.caminando.procedimiento.domain.Procedimiento;
import com.caminando.sede.domain.Sede;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Cita de un paciente con un especialista, en una sede (RB-07).
 *
 * <p>Toda cita pertenece a una sede (RB-07) y a un especialista; el paciente
 * es opcional mientras el estado es {@link EstadoCita#DISPONIBLE}, porque esa
 * franja todavia no tiene paciente asignado. La duracion no es fija: Recepcion
 * la introduce manualmente y {@code fechaHoraFin} se calcula a partir de
 * {@code fechaHoraInicio} y {@code duracionMinutos} (RB-24).
 *
 * <p>Tiene una {@link com.caminando.atencion.domain.Atencion} asociada 1:1
 * cuando pasa a {@link EstadoCita#ATENDIDO} (ADR-037).
 *
 * <p>Su pago (ADR-114) es el de la atencion o el anticipo de Biomecanica:
 * apunta al ultimo, vigente o anulado, y reprogramar lo conserva.
 */
@Entity
@Table(name = "cita")
public class Cita extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false, updatable = false)
    private Sede sede;

    /** Nulo si la cita esta sin asignar: la toma quien la atiende (decision del 2026-12-10). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "especialista_id")
    private Especialista especialista;

    /** Nulo mientras la cita esta {@code DISPONIBLE}: todavia no tiene paciente. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id")
    private Paciente paciente;

    @Column(name = "fecha_hora_inicio", nullable = false)
    private Instant fechaHoraInicio;

    @Column(name = "fecha_hora_fin", nullable = false)
    private Instant fechaHoraFin;

    /** Introducida manualmente por Recepcion; no se asumen intervalos fijos (RB-24). */
    @Column(name = "duracion_minutos", nullable = false)
    private int duracionMinutos;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false)
    private EstadoCita estado;

    /** Observacion de la inasistencia; opcional (RB-11). Solo tiene sentido con {@code NO_ASISTIO}. */
    @Column(name = "observacion_inasistencia")
    private String observacionInasistencia;

    /** Motivo de la consulta, texto libre y opcional, introducido por Recepcion al crear la cita. */
    @Column(name = "motivo")
    private String motivo;

    /**
     * Procedimiento que el paciente quiere al agendar (ADR-103); opcional. La
     * atencion lo propone y el especialista lo confirma o cambia: lo hecho
     * de verdad queda en la atencion.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "procedimiento_previsto_id")
    private Procedimiento procedimientoPrevisto;

    /**
     * Confirmacion (reunion del 2026-09-04): solo en las citas registradas con
     * anticipacion suficiente; nula cuando no aplica. Aparte del estado.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "confirmacion")
    private ConfirmacionCita confirmacion;

    /**
     * Desde cuando esta en consulta (pedido de la clinica del 2026-12-14): lo
     * marcan a mano Recepcion o el especialista; nulo si no lo esta. Solo
     * cuenta mientras la cita sigue Pendiente: al registrar la atencion pasa a
     * Atendido.
     */
    @Column(name = "en_consulta_desde")
    private Instant enConsultaDesde;

    /**
     * Ultimo pago de la cita (decisiones del equipo del 2026-09-13, ADR-114):
     * la atencion cobrada o el anticipo de Biomecanica. Si esta anulado, la
     * cita sigue apuntandolo (quedo anulada, no sin cobrar) hasta que un
     * nuevo cobro lo reemplace. Nulo mientras no se cobro nunca.
     */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id")
    private Pago pago;

    /**
     * El paciente pidio a este especialista (pedido de la clinica del
     * 2026-12-12; el sistema anterior lo llamaba "solicito podologo"). Se
     * refiere al especialista de la cita: cambiarlo lo quita.
     */
    @Column(name = "especialista_solicitado", nullable = false)
    private boolean especialistaSolicitado;

    protected Cita() {
        // Requerido por JPA.
    }

    public Cita(
            Sede sede,
            Especialista especialista,
            Paciente paciente,
            Instant fechaHoraInicio,
            int duracionMinutos,
            EstadoCita estado,
            String motivo) {
        this.sede = sede;
        this.especialista = especialista;
        this.paciente = paciente;
        this.duracionMinutos = duracionMinutos;
        this.estado = estado;
        this.motivo = motivo;
        fijarInicio(fechaHoraInicio, duracionMinutos);
    }

    /** Recalcula {@code fechaHoraFin} a partir del inicio y la duracion (RB-24). */
    public final void fijarInicio(Instant fechaHoraInicio, int duracionMinutos) {
        this.fechaHoraInicio = fechaHoraInicio;
        this.duracionMinutos = duracionMinutos;
        this.fechaHoraFin = fechaHoraInicio.plusSeconds(duracionMinutos * 60L);
    }

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public Especialista getEspecialista() {
        return especialista;
    }

    /** Cita de «cualquier podologo»: aun sin especialista (decision del 2026-12-10). */
    public boolean estaSinAsignar() {
        return especialista == null;
    }

    /** Con otro especialista, lo que el paciente pidio ya no vale para esta cita. */
    public void setEspecialista(Especialista especialista) {
        if (!mismoEspecialista(this.especialista, especialista)) {
            this.especialistaSolicitado = false;
        }
        this.especialista = especialista;
    }

    private static boolean mismoEspecialista(Especialista uno, Especialista otro) {
        if (uno == null || otro == null) {
            return uno == otro;
        }
        return uno == otro || (uno.getId() != null && uno.getId().equals(otro.getId()));
    }

    public boolean isEspecialistaSolicitado() {
        return especialistaSolicitado;
    }

    /** Solo con especialista: lo exige tambien la base (ck_cita_solicitado_con_especialista). */
    public void setEspecialistaSolicitado(boolean especialistaSolicitado) {
        if (especialistaSolicitado && especialista == null) {
            throw new IllegalStateException("Una cita sin asignar no puede tener especialista solicitado.");
        }
        this.especialistaSolicitado = especialistaSolicitado;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public void setPaciente(Paciente paciente) {
        this.paciente = paciente;
    }

    public Instant getFechaHoraInicio() {
        return fechaHoraInicio;
    }

    public Instant getFechaHoraFin() {
        return fechaHoraFin;
    }

    public int getDuracionMinutos() {
        return duracionMinutos;
    }

    public EstadoCita getEstado() {
        return estado;
    }

    public void setEstado(EstadoCita estado) {
        this.estado = estado;
    }

    public String getObservacionInasistencia() {
        return observacionInasistencia;
    }

    public void setObservacionInasistencia(String observacionInasistencia) {
        this.observacionInasistencia = observacionInasistencia;
    }

    public Procedimiento getProcedimientoPrevisto() {
        return procedimientoPrevisto;
    }

    public void setProcedimientoPrevisto(Procedimiento procedimientoPrevisto) {
        this.procedimientoPrevisto = procedimientoPrevisto;
    }

    public Instant getEnConsultaDesde() {
        return enConsultaDesde;
    }

    public void setEnConsultaDesde(Instant enConsultaDesde) {
        this.enConsultaDesde = enConsultaDesde;
    }

    public ConfirmacionCita getConfirmacion() {
        return confirmacion;
    }

    public void setConfirmacion(ConfirmacionCita confirmacion) {
        this.confirmacion = confirmacion;
    }

    public String getMotivo() {
        return motivo;
    }

    public Pago getPago() {
        return pago;
    }

    /** Vigente = registrado y no anulado: es lo que dice si la cita esta pagada. */
    public boolean tienePagoVigente() {
        return pago != null && !pago.estaAnulado();
    }

    public void setPago(Pago pago) {
        this.pago = pago;
    }
}
