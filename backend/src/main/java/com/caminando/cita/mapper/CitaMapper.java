package com.caminando.cita.mapper;

import com.caminando.cita.domain.Cita;
import com.caminando.cita.domain.EstadoCita;
import com.caminando.cita.repository.CitaRepository;
import com.caminando.cita.repository.CitaRepository.ConteoPorEstado;
import com.caminando.cita.service.AlcanceCitas;
import com.caminando.cita.service.CobroDeCita;
import com.caminando.cita.web.AgendaEspecialista;
import com.caminando.cita.web.CitaDetalle;
import com.caminando.cita.web.CitaResumen;
import com.caminando.cita.web.ConteoEstadoCita;
import com.caminando.cita.web.OcupacionEspecialista;
import com.caminando.cita.web.PaginaCitas;
import com.caminando.cita.web.ResumenCitasDelDia;
import com.caminando.especialista.domain.Especialista;
import com.caminando.especialista.web.EspecialistaResumen;
import com.caminando.paciente.mapper.PacienteMapper;
import com.caminando.paciente.web.PacienteResumen;
import com.caminando.pago.web.PagoDetalle;
import com.caminando.pago.web.PagoResumen;
import com.caminando.procedimiento.web.ProcedimientoResumen;
import com.caminando.sede.web.SedeResumen;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/** Traduccion entre la entidad Cita y los objetos de la API. */
@Component
public class CitaMapper {

    private final PacienteMapper pacientes;
    private final CobroDeCita cobros;
    private final AlcanceCitas alcance;
    private final CitaRepository citas;

    public CitaMapper(PacienteMapper pacientes, CobroDeCita cobros, AlcanceCitas alcance, CitaRepository citas) {
        this.pacientes = pacientes;
        this.cobros = cobros;
        this.alcance = alcance;
        this.citas = citas;
    }

    /**
     * La cita de un paciente que quien consulta no ve (ADR-127) sale como
     * ocupacion: sin paciente, motivo ni pago. Asi, ningun listado de citas
     * puede mostrar a un paciente de otro grupo, venga de donde venga.
     */
    public CitaResumen aResumen(Cita cita) {
        return aResumenes(List.of(cita)).getFirst();
    }

    /**
     * Varias citas con una sola consulta para saber cuales son la primera vez
     * de su paciente (decision del 2026-12-08): la agenda entera no cuesta una
     * consulta por tarjeta.
     */
    public List<CitaResumen> aResumenes(List<Cita> lista) {
        Set<Long> yaAtendidos = dePacientesYaAtendidos(lista);
        return lista.stream().map(cita -> aResumen(cita, yaAtendidos)).toList();
    }

    private CitaResumen aResumen(Cita cita, Set<Long> yaAtendidos) {
        boolean visible = alcance.pacienteVisible(cita);
        return new CitaResumen(
                cita.getId(),
                SedeResumen.desde(cita.getSede()),
                EspecialistaResumen.desde(cita.getEspecialista()),
                visible ? pacienteResumen(cita) : null,
                visible,
                visible && cita.getPaciente() != null && !yaAtendidos.contains(cita.getId()),
                cita.getFechaHoraInicio(),
                cita.getFechaHoraFin(),
                cita.getDuracionMinutos(),
                cita.getEstado(),
                cita.getConfirmacion(),
                cita.getEstado() == EstadoCita.PENDIENTE ? cita.getEnConsultaDesde() : null,
                visible ? cita.getMotivo() : null,
                procedimientoPrevisto(cita),
                visible ? PagoResumen.desde(cita.getPago()) : null,
                cita.isEspecialistaSolicitado());
    }

    /** El detalle calcula que se cobraria ahora (ADR-114): una consulta mas, solo aqui y no en los listados. */
    public CitaDetalle aDetalle(Cita cita) {
        CobroDeCita.Cobro cobro = cobros.calcular(cita);
        return new CitaDetalle(
                cita.getId(),
                SedeResumen.desde(cita.getSede()),
                EspecialistaResumen.desde(cita.getEspecialista()),
                pacienteResumen(cita),
                cita.getFechaHoraInicio(),
                cita.getFechaHoraFin(),
                cita.getDuracionMinutos(),
                cita.getEstado(),
                cita.getConfirmacion(),
                cita.getEstado() == EstadoCita.PENDIENTE ? cita.getEnConsultaDesde() : null,
                cita.getObservacionInasistencia(),
                cita.getMotivo(),
                procedimientoPrevisto(cita),
                cita.getPago() == null ? null : PagoDetalle.desde(cita.getPago()),
                cobro == null ? null : cobro.importe(),
                cobros.estadoDe(cita, cobro),
                cita.isEspecialistaSolicitado());
    }

    public PaginaCitas aPagina(Page<Cita> pagina) {
        return new PaginaCitas(
                aResumenes(pagina.getContent()),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    /**
     * Agenda del especialista en todas sus sedes. {@code conAcceso} dice, por
     * sede, si quien consulta puede ver al paciente (RB-04): de una sede ajena,
     * o con un paciente de otro grupo (ADR-127), la cita se devuelve como
     * ocupacion, sin paciente ni motivo.
     */
    public AgendaEspecialista aAgendaEspecialista(
            Especialista especialista, List<Cita> citas, Predicate<Long> conAcceso) {
        return new AgendaEspecialista(
                EspecialistaResumen.desde(especialista),
                especialista.getSedes().stream().map(SedeResumen::desde).toList(),
                citas.stream()
                        .map(cita -> aOcupacion(
                                cita, conAcceso.test(cita.getSede().getId()) && alcance.pacienteVisible(cita)))
                        .toList());
    }

    private OcupacionEspecialista aOcupacion(Cita cita, boolean pacienteVisible) {
        return new OcupacionEspecialista(
                cita.getId(),
                SedeResumen.desde(cita.getSede()),
                cita.getFechaHoraInicio(),
                cita.getFechaHoraFin(),
                cita.getDuracionMinutos(),
                cita.getEstado(),
                pacienteVisible,
                pacienteVisible ? pacienteResumen(cita) : null,
                pacienteVisible ? cita.getMotivo() : null);
    }

    private Set<Long> dePacientesYaAtendidos(List<Cita> lista) {
        List<Long> ids = lista.stream()
                .filter(cita -> cita.getPaciente() != null)
                .map(Cita::getId)
                .toList();
        return ids.isEmpty() ? Set.of() : new HashSet<>(citas.dePacientesYaAtendidos(ids));
    }

    private static ProcedimientoResumen procedimientoPrevisto(Cita cita) {
        return cita.getProcedimientoPrevisto() == null ? null : ProcedimientoResumen.desde(cita.getProcedimientoPrevisto());
    }

    private PacienteResumen pacienteResumen(Cita cita) {
        return cita.getPaciente() == null ? null : pacientes.aResumen(cita.getPaciente());
    }

    /** Para los indicadores de Inicio: recuento de citas del dia por estado (RB-09). */
    public ResumenCitasDelDia aResumenDelDia(List<ConteoPorEstado> conteos) {
        return new ResumenCitasDelDia(
                conteos.stream().map(c -> new ConteoEstadoCita(c.getEstado(), c.getTotal())).toList());
    }
}
